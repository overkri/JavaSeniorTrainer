# 10. Spring internals и @Transactional

## Зачем это на собесе

Почти каждый Java-сервис на Spring, и почти каждый сеньорский вопрос про
транзакции — это вопрос про **прокси**. Люди годами пишут `@Transactional` и не
понимают, почему:
- self-invocation не открывает новую транзакцию;
- checked exception не откатывает;
- `REQUIRES_NEW` вешает пул;
- `UnexpectedRollbackException` появляется там, где «всё поймали».

## IoC и DI

- `BeanFactory` — базовый контейнер; `ApplicationContext` — плюс события,
  i18n, ресурсы, AOP.
- Bean definition: класс, scope, зависимости, init/destroy, lazy.
- Внедрение: constructor (предпочтительно), setter, field.
- `@Autowired` по типу, `@Qualifier` — по имени; `@Primary` — дефолт.
- `@Component`, `@Service`, `@Repository`, `@Controller` — стереотипы.

### Жизненный цикл бина

1. Создание экземпляра.
2. Внедрение зависимостей.
3. `BeanNameAware`, `BeanFactoryAware`, `ApplicationContextAware`.
4. `BeanPostProcessor.postProcessBeforeInitialization`.
5. `@PostConstruct` / `InitializingBean.afterPropertiesSet` / init-method.
6. `BeanPostProcessor.postProcessAfterInitialization` — здесь создаются AOP-прокси.
7. Использование.
8. `@PreDestroy` / `DisposableBean.destroy` / destroy-method.

<details>
<summary>Почему AOP-прокси создаётся после init, а не до?</summary>

Прокси должен обернуть уже инициализированный бин, поэтому
`BeanPostProcessor.postProcessAfterInitialization` — правильная точка. Если
создать прокси раньше, можно потерять инициализацию/зависимости.
</details>

## Scopes

- `singleton` — один на контейнер;
- `prototype` — новый на каждый `getBean`;
- `request`, `session`, `application`, `websocket` — web-scopes;
- prototype в singleton: если внедрить напрямую, получите один экземпляр;
  используйте `ObjectProvider`, `@Lookup` или scoped proxy.

<details>
<summary>Почему prototype-бин в singleton ведёт себя как singleton?</summary>

Singleton создаётся один раз и получает один экземпляр prototype при внедрении.
Новые экземпляры не создаются. Нужен `ObjectProvider.getObject()` на каждый
вызов или `@Lookup`.
</details>

## Циклические зависимости

- constructor injection — цикл не разрешается, контекст падает;
- field/setter — Spring может разрешить через early references (three-level
  cache), но это хрупко;
- `@Lazy` на одной зависимости — прокси, откладывает создание;
- Spring Boot 2.6+ по умолчанию запрещает circular references;
- правильно — перепроектировать: выделить третий бин, событие, интерфейс.

<details>
<summary>Почему циклическая зависимость — запах?</summary>

Она означает, что два компонента слишком связаны и, вероятно, смешивают
ответственности. Даже если Spring разрешит цикл, тестировать и понимать такой
код сложнее. Лучше разорвать зависимость через интерфейс/событие/сервис.
</details>

## AOP и прокси

Spring AOP создаёт прокси:

- **JDK dynamic proxy** — если бин реализует интерфейс (дефолт чистого Spring AOP);
- **CGLIB** — если интерфейса нет или `proxyTargetClass=true`;
- Spring Boot включает `proxyTargetClass=true`, поэтому там чаще CGLIB;
- прокси наследует класс (CGLIB) или реализует интерфейс (JDK).

Следствия:

- **self-invocation** (`this.method()`) не проходит через прокси → аннотация
  игнорируется;
- `private`/`final`/`static` методы не советуются;
- `@Transactional` на интерфейсе работает, но лучше на классе/методе;
- `AopContext.currentProxy()` работает только с `exposeProxy=true` (не
  рекомендуется);
- `@Async`, `@Cacheable`, `@Retryable` страдают тем же.

<details>
<summary>Как починить self-invocation?</summary>

1) Вынести метод в отдельный бин и вызвать через прокси. 2) Внедрить self-прокси
(`@Lazy` self). 3) Использовать `TransactionTemplate`/`TransactionOperations`.
4) Перепроектировать, чтобы граница транзакции была на вызывающем бине.
</details>

## @Transactional

```java
@Transactional(
    propagation = Propagation.REQUIRED,
    isolation = Isolation.READ_COMMITTED,
    readOnly = false,
    timeout = 5,
    rollbackFor = Exception.class)
public void transfer(...) { ... }
```

Как работает:

1. Прокси перехватывает вызов.
2. `PlatformTransactionManager` открывает/присоединяет транзакцию.
3. Выполняется метод.
4. Commit или rollback по правилам.

### Propagation

| Propagation | Поведение |
|-------------|-----------|
| `REQUIRED` | join existing или новая |
| `REQUIRES_NEW` | приостановить внешнюю, новая независимая |
| `NESTED` | savepoint внутри внешней; без внешней — REQUIRED |
| `SUPPORTS` | join, если есть; иначе без транзакции |
| `NOT_SUPPORTED` | приостановить внешнюю, без транзакции |
| `MANDATORY` | требует внешнюю, иначе `IllegalTransactionStateException` |
| `NEVER` | требует отсутствие, иначе исключение |

<details>
<summary>Почему `REQUIRES_NEW` может исчерпать пул соединений?</summary>

Внешняя транзакция держит соединение. Внутренняя `REQUIRES_NEW` берёт второе
соединение из пула. Если таких вызовов много и пул маленький, потоки ждут
соединение, которое освободится только после завершения внешней транзакции.
Получается deadlock на пуле, хотя БД свободна.
</details>

### Rollback rules

- по умолчанию rollback на `RuntimeException` и `Error`;
- checked exception → commit, если не указан `rollbackFor`;
- `noRollbackFor` — исключения, которые не откатывают;
- исключение, пойманное внутри метода, не откатывает транзакцию;
- `UnexpectedRollbackException` — внутренний REQUIRED пометил транзакцию
  rollback-only, внешний попытался commit.

<details>
<summary>Почему `@Transactional` не откатил checked exception?</summary>

Spring по умолчанию следует EJB-правилу: checked exceptions не считаются
системными сбоями. Укажите `rollbackFor = Exception.class` или бросайте
RuntimeException. Это частая ошибка при работе с `IOException`.
</details>

### readOnly

- это **hint**, а не гарантия;
- Hibernate может выставить `FlushMode.MANUAL`, запретить dirty checking;
- некоторые БД/драйверы оптимизируют;
- не защищает от записи; для безопасности нужны права/архитектура.

### Isolation

`@Transactional(isolation = ...)` действует только при создании новой
транзакции. Если метод присоединился к существующей, уровень не меняется
(если не включена валидация существующей транзакции).

<details>
<summary>Можно ли смешивать isolation в одной транзакции?</summary>

Нет. Уровень задаётся при старте транзакции. Вложенный метод с другим
isolation либо присоединится (и уровень останется внешним), либо должен идти в
`REQUIRES_NEW`. Spring может валидировать существующую транзакцию, но это
дополнительная настройка.
</details>

### NESTED vs REQUIRES_NEW

- `NESTED` — savepoint; откат внутренней части возвращает внешнюю к savepoint;
  внешняя может закоммититься. Требует поддержки savepoint (JDBC — да,
  JPA — зависит от dialect/менеджера).
- `REQUIRES_NEW` — отдельная транзакция; коммитится независимо; держит второе
  соединение; внешняя не может откатить её.

<details>
<summary>Что будет, если `NESTED` бросит исключение, а внешний метод его поймает?</summary>

Spring откатится к savepoint, внутренние изменения исчезнут, внешняя
транзакция продолжит и сможет закоммититься. Это отличие от `REQUIRED`, где
транзакция помечается rollback-only и commit приведёт к
`UnexpectedRollbackException`.
</details>

### @Async и транзакции

- `@Async` выполняется в другом потоке;
- транзакционный контекст не переходит автоматически;
- `@Transactional` на async-методе не даст ожидаемого, если вызов идёт из того
  же бина (self-invocation) или если транзакция внешняя;
- для независимой работы — `REQUIRES_NEW` внутри async-бина или
  `TransactionTemplate`;
- MDC/trace context тоже нужно пробрасывать.

<details>
<summary>Почему `@Transactional` и `@Async` на одном методе — плохая идея?</summary>

Они конфликтуют: транзакция привязана к потоку, а `@Async` уводит выполнение в
другой поток. Порядок прокси/аспектов может дать неожиданный результат:
транзакция откроется и сразу закроется, а работа пойдёт без неё. Разделяйте
границы: async-метод внутри вызывает транзакционный сервис.
</details>

### События

`@TransactionalEventListener(phase = AFTER_COMMIT)` — обработчик вызывается
после коммита. Удобно для отправки событий/писем, но:
- по умолчанию не сработает без транзакции;
- afterCommit не гарантирует, что side effect выполнится (процесс может
  упасть) — для надёжности outbox.

## Spring Boot

- auto-configuration через `@ConditionalOnClass/Bean/MissingBean`;
- `spring.factories` → `AutoConfiguration.imports` (Boot 3+);
- `@ConfigurationProperties` для типизированного конфига;
- Actuator: health, metrics, env, thread dump;
- failure analyzers — читаемые ошибки старта;
- профили (`@Profile`, `spring.profiles.active`).

<details>
<summary>Как понять, почему бин не создался?</summary>

Запустить с `--debug` (condition report), посмотреть `ConditionEvaluationReport`,
проверить `@ConditionalOn...`, порядок auto-configuration, missing bean,
конфликт профилей. Actuator `/conditions` помогает в runtime.
</details>

## MVC

- `DispatcherServlet` → HandlerMapping → HandlerAdapter → View;
- filters (servlet) vs interceptors (Spring MVC);
- `@ControllerAdvice`/`@ExceptionHandler` для ошибок;
- `@Valid` + `BindingResult`; валидация групп;
- content negotiation, `@ResponseStatus`, `ProblemDetail` (RFC 7807).

## Тесты

- `@SpringBootTest` — полный контекст, медленно; кэшируется по конфигурации;
- slice-тесты (`@WebMvcTest`, `@DataJpaTest`) — быстрее, но контекст другой;
- `@MockBean`/`@MockitoBean` (Boot 3.4+/4) — замена бинов;
- Testcontainers — реальная БД/брокер;
- `@DirtiesContext` — ломает кэш контекста, использовать редко;
- `@Transactional` на тесте — rollback, но может маскировать поведение
  (REQUIRES_NEW, async, кэши).

<details>
<summary>Почему `@Transactional` на тесте может скрыть баг?</summary>

Тест откатывает всё в конце, но код в проде коммитит. Плюс тестовая транзакция
влияет на propagation, visibility и кэши: `REQUIRES_NEW`/`NESTED` ведут себя
иначе. Для проверки коммитов/откатов тест должен быть без `@Transactional`.
</details>

## Лаб

`springlab/.../tx/`:
- `OuterService.requiredWithRequiresNew` — внутренняя коммитится, внешняя
  откатывается;
- `requiredWithNested` — savepoint;
- `selfInvocationBug` — починить через прокси;
- `CheckedExceptionService` — добавить `rollbackFor`.

Тесты: `TransactionPropagationTest`.

## Вопросы на собесе

1. Как работает `@Transactional` под капотом?
2. Почему self-invocation игнорирует аннотацию?
3. `REQUIRED` vs `REQUIRES_NEW` vs `NESTED`?
4. Почему checked exception не откатывает?
5. Что такое `UnexpectedRollbackException`?
6. Почему `REQUIRES_NEW` может исчерпать пул?
7. Как работает жизненный цикл бина?
8. Почему циклическая зависимость — проблема?
9. Чем JDK proxy отличается от CGLIB?
10. Почему `@Async` + `@Transactional` опасны?

<details>
<summary>Ответы кратко</summary>

1. Прокси + `TransactionInterceptor` + `PlatformTransactionManager`:
   открыть/присоединить, выполнить, commit/rollback.
2. Вызов `this.method()` не проходит через прокси; аннотация не перехватывается.
3. REQUIRED join/create; REQUIRES_NEW отдельная транзакция; NESTED savepoint.
4. Spring по умолчанию откатывает только RuntimeException/Error; нужен
   `rollbackFor`.
5. Внутренний REQUIRED пометил транзакцию rollback-only, внешний попытался
   commit.
6. Внешняя держит соединение, внутренняя берёт второе; пул исчерпывается.
7. Instantiate → populate → aware → BPP before → init → BPP after → use →
   destroy.
8. Смешение ответственностей, хрупкое создание, сложно тестировать; Spring Boot
   запрещает по умолчанию.
9. JDK — через интерфейс; CGLIB — через наследование класса; final/private
   методы CGLIB не советует.
10. Транзакция привязана к потоку, async уводит в другой; порядок аспектов
    может дать работу без транзакции.
</details>
