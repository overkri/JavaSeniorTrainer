# Квиз 10. Spring internals и @Transactional

### 1. Как работает `@Transactional`?

<details>
<summary>Ответ</summary>

Spring создаёт прокси вокруг бина. `TransactionInterceptor` через
`PlatformTransactionManager` открывает или присоединяет транзакцию, выполняет
метод и делает commit/rollback по правилам. Без прокси (self-invocation)
аннотация не работает.
</details>

### 2. Почему self-invocation игнорирует `@Transactional`?

<details>
<summary>Ответ</summary>

Вызов `this.method()` не проходит через прокси, поэтому interceptor не
срабатывает. Решения: вынести в другой бин, self-прокси, `TransactionTemplate`,
перепроектировать границу.
</details>

### 3. `REQUIRED` vs `REQUIRES_NEW`.

<details>
<summary>Ответ</summary>

`REQUIRED` присоединяется к существующей транзакции или создаёт новую.
`REQUIRES_NEW` приостанавливает внешнюю и открывает независимую: её commit не
зависит от внешней, её rollback не откатывает внешнюю.
</details>

### 4. `REQUIRES_NEW` vs `NESTED`.

<details>
<summary>Ответ</summary>

`REQUIRES_NEW` — отдельная транзакция и второе соединение. `NESTED` — savepoint
внутри внешней; откат внутренней части не откатывает внешнюю. Без внешней
NESTED ведёт себя как REQUIRED.
</details>

### 5. Почему checked exception не откатывает транзакцию?

<details>
<summary>Ответ</summary>

Spring по умолчанию откатывает только `RuntimeException` и `Error`. Checked
exception считается ожидаемым. Нужен `rollbackFor = Exception.class` или
обёртка в RuntimeException.
</details>

### 6. Что такое `UnexpectedRollbackException`?

<details>
<summary>Ответ</summary>

Внутренний REQUIRED-метод пометил общую транзакцию rollback-only (например,
бросил исключение), внешний поймал его и попытался commit. Spring не может
закоммитить и бросает исключение.
</details>

### 7. Почему `REQUIRES_NEW` может исчерпать connection pool?

<details>
<summary>Ответ</summary>

Внешняя транзакция держит соединение, внутренняя REQUIRES_NEW берёт второе.
При массовых вызовах пул кончается; потоки ждут соединение, которое не
освободится до завершения внешней.
</details>

### 8. Опишите жизненный цикл бина.

<details>
<summary>Ответ</summary>

Создание → внедрение зависимостей → Aware-интерфейсы → BPP before → init
(`@PostConstruct`/afterPropertiesSet/init-method) → BPP after (AOP-прокси) →
использование → destroy (`@PreDestroy`/destroy).
</details>

### 9. Почему циклическая зависимость — проблема?

<details>
<summary>Ответ</summary>

Она указывает на смешение ответственностей и делает создание/тестирование
хрупким. Constructor injection цикл не разрешает; Spring Boot 2.6+ запрещает
circular references по умолчанию. Лучше разорвать через интерфейс/событие/
третий бин.
</details>

### 10. JDK proxy vs CGLIB.

<details>
<summary>Ответ</summary>

JDK proxy работает через интерфейс; CGLIB — через наследование класса.
CGLIB не может советовать final/private методы; JDK proxy требует интерфейс.
Spring Boot по умолчанию часто использует CGLIB (`proxyTargetClass=true`).
</details>

### 11. Почему `@Async` + `@Transactional` на одном методе — плохо?

<details>
<summary>Ответ</summary>

Транзакция привязана к потоку, а `@Async` уводит выполнение в другой. Порядок
аспектов может привести к тому, что транзакция откроется и закроется до
работы. Разделяйте: async-метод вызывает транзакционный сервис.
</details>

### 12. Что делает `readOnly = true`?

<details>
<summary>Ответ</summary>

Это hint: Hibernate может выставить `FlushMode.MANUAL`, драйвер/БД могут
оптимизировать. Это не гарантия отсутствия записи; для безопасности нужны
права/архитектура.
</details>

### 13. Можно ли менять isolation внутри одной транзакции?

<details>
<summary>Ответ</summary>

Нет. Уровень задаётся при старте транзакции. Вложенный метод либо
присоединится к внешней (уровень останется внешним), либо должен идти в
`REQUIRES_NEW`.
</details>

### 14. Что такое `@TransactionalEventListener(AFTER_COMMIT)`?

<details>
<summary>Ответ</summary>

Обработчик события вызывается после коммита транзакции. Удобно для side
effects, но по умолчанию не сработает без транзакции; afterCommit не гарантирует
доставку при падении процесса — для надёжности outbox.
</details>

### 15. Почему `@Transactional` на тесте может скрыть баг?

<details>
<summary>Ответ</summary>

Тест откатывает всё в конце, а прод коммитит. Тестовая транзакция влияет на
propagation, visibility, REQUIRES_NEW/NESTED и кэши. Для проверки коммитов
нужен тест без `@Transactional`.
</details>
