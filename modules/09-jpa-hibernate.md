# 09. JPA/Hibernate и N+1

## Зачем это на собесе

JPA — самый частый источник «магии» в Java-сервисах. На собеседовании проверяют,
понимаете ли вы:
- когда Hibernate делает запрос, а когда отдаёт из persistence context;
- почему на 10 сущностей летит 11 SQL;
- почему `LazyInitializationException` появляется в контроллере;
- почему `saveAll` в цикле работает медленно.

Сеньор должен уметь читать SQL-лог и объяснять поведение ORM, а не «настраивать
магические свойства».

## Persistence context

`EntityManager` — это unit of work. Внутри него:

- сущности в состоянии **managed**;
- первый уровень кэша: повторный `find` по id не идёт в БД;
- dirty checking: Hibernate сравнивает состояние на flush и генерирует UPDATE;
- flush — синхронизация с БД, но не commit;
- после commit/close сущности становятся **detached**.

Состояния:

- **transient/new** — ещё не в БД;
- **managed** — в persistence context;
- **detached** — была managed, но контекст закрыт;
- **removed** — помечена на удаление.

<details>
<summary>Чем `flush()` отличается от `commit()`?</summary>

`flush()` отправляет накопленные изменения в БД (INSERT/UPDATE/DELETE), но
транзакция ещё может откатиться. `commit()` делает flush и фиксирует транзакцию.
Можно делать flush вручную, чтобы получить id или проверить constraint, но
злоупотребление ломает batch.
</details>

## N+1: главная проблема

```java
List<Customer> customers = customerRepository.findAll(); // 1 запрос
for (Customer c : customers) {
    c.getOrders().size(); // ещё N запросов
}
```

Причины:

- `@OneToMany`/`@ManyToMany` по умолчанию `LAZY`;
- `@ManyToOne`/`@OneToOne` по умолчанию `EAGER` (часто неожиданно);
- доступ к ленивой коллекции вне транзакции/в цикле;
- сериализация сущности в JSON дергает все поля.

### Как обнаружить

- Hibernate Statistics: `hibernate.generate_statistics=true`,
  `getPrepareStatementCount()`;
- SQL-лог: `spring.jpa.show-sql=true` (только для локальной отладки);
- p6spy/datasource-proxy;
- APM/трейсы: много одинаковых запросов;
- тест с assert на количество запросов (как в лабе).

### Как исправить

1. **JOIN FETCH**:

```java
@Query("select c from Customer c join fetch c.orders where c.id = :id")
Optional<Customer> findWithOrders(@Param("id") Long id);
```

2. **@EntityGraph**:

```java
@EntityGraph(attributePaths = "orders")
List<Customer> findAll();
```

3. **Batch fetching**:

```yaml
spring.jpa.properties.hibernate.default_batch_fetch_size: 50
```

или `@BatchSize(size = 50)` на коллекции. Hibernate загрузит коллекции пачками,
а не по одной.

4. **DTO projection** — лучший вариант, если нужны только агрегаты:

```java
@Query("""
    select new com.example.CustomerSummary(c.id, c.name, count(o.id))
    from Customer c left join c.orders o
    group by c.id, c.name
    """)
List<CustomerSummary> findSummaries();
```

5. **Два запроса**: загрузить id/страницу, затем одним `IN` — данные.

<details>
<summary>Почему `join fetch` + пагинация — плохая идея?</summary>

JOIN размножает строки (один заказ = одна строка), и Hibernate не может
корректно применить `LIMIT` на уровне БД — он делает in-memory pagination
(предупреждение HHH000104). Для пагинации используйте два запроса: сначала
id/сущности без коллекции, затем коллекции по `IN`, либо DTO-проекцию.
</details>

## LazyInitializationException и OSIV

`LazyInitializationException` возникает, когда код обращается к ленивой
коллекции после закрытия `EntityManager`.

Anti-pattern **Open Session in View** (OSIV) держит сессию открытой до конца
HTTP-запроса. Это «лечит» исключение, но:
- соединение с БД занято дольше;
- N+1 прячется;
- транзакция/сессия живёт во время сериализации;
- сложнее контролировать границы.

Правильно: загрузить нужные данные в сервисе (DTO/join fetch) и вернуть
detached DTO. `spring.jpa.open-in-view=false` — хороший старт.

<details>
<summary>Почему сериализация сущности в JSON — плохая идея?</summary>

Она дергает ленивые поля (N+1 или LazyInitializationException), тянет лишние
данные, раскрывает внутреннюю модель, создаёт циклические ссылки и связывает
API с схемой БД. Используйте DTO.
</details>

## Fetch types

- `@ManyToOne`/`@OneToOne` — EAGER по умолчанию; часто лучше LAZY + явная
  загрузка;
- `@OneToMany`/`@ManyToMany` — LAZY по умолчанию;
- EAGER не гарантирует один запрос: Hibernate может сделать secondary select;
- `@EntityGraph`/join fetch — управляемая загрузка.

Правило: **все связи LAZY**, а нужное загружайте явно под сценарий.

## equals/hashCode для сущностей

Проблемы:

- id генерируется после persist; до этого `id == null` у всех новых;
- прокси Hibernate ломает `getClass()`;
- mutable-поля меняются;
- `equals` по id у detached-сущностей может дать ложные совпадения.

Варианты:

- business key (email, номер заказа) — если он immutable и уникален;
- id + `Hibernate.getClass()` для прокси;
- не использовать сущности в `HashSet`/ключах map без необходимости.

<details>
<summary>Почему `equals` по id опасен для новых сущностей?</summary>

У двух новых сущностей `id == null`, и `Objects.equals(null, null)` вернёт
true — они «равны», хотя это разные объекты. Нужен business key или
identity-семантика до persist.
</details>

## Генерация id и batching

- `IDENTITY` — id выдаёт БД при INSERT; Hibernate не может батчить INSERT,
  потому что нужен id после каждого;
- `SEQUENCE` — id выдаётся заранее, батчинг возможен; используйте
  `allocationSize` (pooled optimizer);
- `TABLE` — медленно, избегайте;
- UUID — распределённо, но индекс больше/менее локален.

Для batch:

```yaml
spring.jpa.properties.hibernate.jdbc.batch_size: 50
spring.jpa.properties.hibernate.order_inserts: true
spring.jpa.properties.hibernate.order_updates: true
```

и периодически `flush()`/`clear()`, иначе persistence context растёт и dirty
checking становится дорогим.

<details>
<summary>Почему `saveAll` из 10 000 сущностей может быть медленным?</summary>

Каждый `save` делает persist, но flush/insert может идти по одному; при
IDENTITY батчинг невозможен; persistence context накапливает 10 000 managed
сущностей, dirty checking и память растут. Нужны SEQUENCE, batch_size,
flush/clear порциями.
</details>

## Кэши

- **first-level** — persistence context, всегда включён, живёт в транзакции;
- **second-level** — общий для EntityManagerFactory (Ehcache/Caffeine),
  требует настройки и инвалидации;
- **query cache** — кэширует результаты запросов, легко получить stale data;
- в распределённой системе локальный L2-кэш без инвалидации — источник багов.

<details>
<summary>Когда L2-кэш вредит?</summary>

Когда данные часто меняются, несколько инстансов пишут в одну БД, а инвалидация
не распределена. Один инстанс видит старые данные, другой — новые. Кэшируйте
только действительно read-mostly справочники с понятной стратегией инвалидации.
</details>

## Блокировки в JPA

```java
@Version
private long version;

@Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("select a from Account a where a.id = :id")
Optional<Account> findForUpdate(@Param("id") Long id);
```

- optimistic — `@Version`, `OptimisticLockException` при конфликте;
- pessimistic — `PESSIMISTIC_READ/WRITE`, таймауты;
- `@Lock` работает вместе с транзакцией; вне транзакции — ошибка.

## Spring Data

- derived queries (`findByEmail`, `findTop10By...`);
- `@Query` для сложных запросов;
- projections (interface/record/DTO);
- `Page` делает `count`-запрос, `Slice` — нет; для бесконечной прокрутки —
  `Slice`/keyset;
- `@Modifying` для UPDATE/DELETE + `@Transactional`;
- `@EntityGraph` для загрузки связей.

## Лаб

`data/.../jpa/CustomerQueryService.java` — победите N+1 на 10 клиентах.
Тест `CustomerNPlusOneTest` считает `prepareStatementCount` и требует ≤ 1.
Reference solution — JPQL projection с `count`.

## Вопросы на собесе

1. Что такое persistence context и какие состояния у сущности?
2. Чем flush отличается от commit?
3. Как возникает N+1 и как его найти?
4. Назовите 4 способа исправить N+1.
5. Почему join fetch + pagination — проблема?
6. Что такое OSIV и почему это anti-pattern?
7. Почему `LazyInitializationException` появляется в контроллере?
8. Как генерировать id для batch insert?
9. Как работает optimistic locking в JPA?
10. Когда L2-кэш опасен?

<details>
<summary>Ответы кратко</summary>

1. Unit of work с first-level кэшем; состояния new/managed/detached/removed.
2. Flush отправляет SQL, commit фиксирует; после flush можно откатить.
3. Ленивые связи в цикле/сериализации; находится по statistics, SQL-логу,
   APM; лечится fetch/entity graph/batch/DTO.
4. JOIN FETCH, @EntityGraph, batch size, DTO projection, два запроса.
5. JOIN размножает строки, LIMIT применяется не к корневым сущностям; Hibernate
   делает in-memory pagination.
6. Держит сессию/соединение на весь запрос, скрывает N+1, удлиняет транзакцию;
   лучше DTO в сервисе.
7. Сессия закрыта, коллекция не инициализирована; нужен fetch/DTO внутри
   транзакции.
8. SEQUENCE с allocationSize, batch_size, flush/clear; IDENTITY мешает batch.
9. `@Version` + UPDATE WHERE version; при 0 строк — OptimisticLockException,
   retry.
10. При частых изменениях и нескольких инстансах без распределённой
    инвалидации — stale data.
</details>
