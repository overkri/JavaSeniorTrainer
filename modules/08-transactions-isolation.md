# 08. Транзакции, изоляция, блокировки

## Зачем это на собесе

Это любимая тема сеньорских интервью, потому что она соединяет теорию и
продакшен. Вопросы звучат просто:
- «Какие уровни изоляции знаете?»
- «Как воспроизвести lost update?»
- «Чем `REQUIRES_NEW` отличается от `NESTED`?»
- «Почему у вас дедлоки и как вы их лечите?»

Ответ мидла — определения. Ответ сеньора — сценарии, SQL, последствия и как
отлаживать.

## ACID

- **Atomicity** — всё или ничего;
- **Consistency** — инварианты БД/приложения;
- **Isolation** — конкурентные транзакции не видят промежуточных состояний
  (в пределах выбранного уровня);
- **Durability** — после commit данные переживут падение (WAL, fsync).

ACID не говорит, *какой* уровень изоляции. Это отдельный выбор с ценой по
производительности.

## Аномалии

| Аномалия | Что происходит |
|----------|----------------|
| Dirty read | читаем незакоммиченные данные другого |
| Non-repeatable read | повторное чтение той же строки даёт другое значение |
| Phantom read | повторный range-запрос возвращает новые/удалённые строки |
| Read skew | транзакция видит часть изменений, но не все (несогласованный снимок) |
| Lost update | два чтения, два обновления — одно затирает другое |
| Write skew | две транзакции читают одно условие, каждая меняет свою строку, вместе нарушают инвариант |
| Serialization anomaly | результат конкурентного выполнения не эквивалентен никакому последовательному |

### Lost update

```sql
-- tx1 и tx2
select balance from accounts where id = 1; -- обе видят 100
update accounts set balance = 200 where id = 1; -- обе пишут 200
commit;
-- итог 200, а должно быть 300
```

### Write skew

```sql
-- на смене двое врачей; правило: хотя бы двое
-- tx1
select count(*) from doctors where on_call; -- 2
update doctors set on_call = false where id = 1;
-- tx2
select count(*) from doctors where on_call; -- 2
update doctors set on_call = false where id = 2;
commit; -- итог 0 на смене, инвариант нарушен
```

## Уровни изоляции

| Уровень | Dirty | Non-repeatable | Phantom | Lost update | Write skew |
|---------|-------|----------------|---------|-------------|------------|
| Read uncommitted | да* | да | да | да | да |
| Read committed | нет | да | да | да | да |
| Repeatable read | нет | нет | нет** | нет*** | да |
| Serializable | нет | нет | нет | нет | нет |

\* PostgreSQL не поддерживает dirty read и трактует Read uncommitted как Read
committed.
\** В PostgreSQL Repeatable read не пропускает фантомы; в MySQL InnoDB —
next-key locks.
\*** В PostgreSQL конкурентное обновление может привести к serialization
failure, а не к тихой потере.

<details>
<summary>Почему Repeatable read в PostgreSQL не пропускает фантомы?</summary>

Он использует snapshot isolation: транзакция видит снимок на момент первого
запроса. Новые закоммиченные строки в этот снимок не попадают. Это сильнее
стандартного Repeatable read, но всё ещё не Serializable: возможны write skew.
</details>

### Serializable в PostgreSQL

Использует SSI (Serializable Snapshot Isolation): отслеживает конфликты
чтения/записи и может прервать транзакцию с ошибкой
`could not serialize access due to read/write dependencies among transactions`
(SQLState `40001`). Приложение обязано **повторить** транзакцию.

<details>
<summary>Serializable = «медленно и без конкурентности»?</summary>

Нет. SSI не блокирует всё подряд, а оптимистично отслеживает конфликты. Цена —
возможные aborts и retry. Для конкурентных инвариантов (write skew) это часто
дешевле, чем ручные locks на всё.
</details>

## MVCC в PostgreSQL

- каждая строка имеет версии (`xmin`, `xmax`);
- транзакция видит версии, закоммиченные до её snapshot;
- update создаёт новую версию, старая остаётся до VACUUM;
- `VACUUM` чистит мёртвые версии; без него растёт bloat;
- `VACUUM FULL` переписывает таблицу и блокирует;
- transaction ID wraparound — критическая операция; следите за
  `autovacuum`/`age(datfrozenxid)`.

<details>
<summary>Почему после массового UPDATE таблица разрослась?</summary>

MVCC оставляет старые версии строк для snapshot'ов. UPDATE пишет новые версии,
старые становятся dead, но занимают место до VACUUM. Если autovacuum не
успевает, таблица и индексы раздуваются. `VACUUM FULL`/`pg_repack` сжимают, но
дорого.
</details>

## Блокировки

### Строчные

```sql
select * from accounts where id = 1 for update;
select * from accounts where id = 1 for no key update;
select * from accounts where id = 1 for share;
select * from accounts where id = 1 for key share;
```

- `FOR UPDATE` — сильная блокировка, блокирует update/delete и key share;
- `FOR NO KEY UPDATE` — не блокирует FK-проверки;
- `FOR SHARE` — разделяемая;
- `FOR KEY SHARE` — слабая, для FK;
- `NOWAIT` — не ждать, сразу ошибка;
- `SKIP LOCKED` — пропустить занятые строки (очереди).

<details>
<summary>Где `SKIP LOCKED` особенно полезен?</summary>

В очереди задач на БД: несколько воркеров делают
`select ... where status='NEW' order by id for update skip locked limit 1`.
Каждый берёт свою строку, не блокируя остальных. Это простой способ сделать
конкурентный consumer без Kafka.
</details>

### Табличные и advisory

- `LOCK TABLE ... IN ACCESS EXCLUSIVE MODE` — блокирует всё; используйте
  осторожно;
- `pg_advisory_lock(key)` — прикладная блокировка, не привязана к строке;
- `pg_try_advisory_lock` — без ожидания;
- advisory locks хороши для singleton-задач, но не заменяют нормальную
  координацию.

## Deadlock

PostgreSQL сам находит цикл и прерывает одну транзакцию с SQLState `40P01`.
Приложение должно **повторить** её.

Профилактика:

- захватывайте ресурсы в одном порядке (например, по возрастанию id);
- используйте `SELECT ... FOR UPDATE` с сортировкой;
- не держите транзакцию во время HTTP-вызовов;
- сокращайте транзакции;
- `lock_timeout`/`statement_timeout`;
- мониторинг `pg_locks`, `pg_stat_activity`.

<details>
<summary>Почему перевод денег между счетами — классический deadlock?</summary>

tx1 блокирует счёт A, tx2 — счёт B, затем tx1 ждёт B, tx2 ждёт A. Цикл.
Решение: блокировать счета в детерминированном порядке (например, меньший id
первым) или использовать одну атомарную операцию/очередь.
</details>

## «Вложенные транзакции»

В большинстве БД **настоящих вложенных транзакций нет**. Есть:

- **savepoint** — точка внутри транзакции, к которой можно откатиться;
- **новая независимая транзакция** (`REQUIRES_NEW`) — она коммитится/откатывается
  отдельно, внешняя её не откатывает;
- **join** — внутренний вызов просто участвует во внешней транзакции.

### Spring propagation

| Propagation | Поведение |
|-------------|-----------|
| `REQUIRED` (default) | join existing или создать новую |
| `REQUIRES_NEW` | приостановить внешнюю, создать новую |
| `NESTED` | savepoint внутри внешней; без внешней — как REQUIRED |
| `SUPPORTS` | join, если есть; иначе без транзакции |
| `NOT_SUPPORTED` | приостановить внешнюю, выполнить без транзакции |
| `MANDATORY` | требует внешнюю, иначе исключение |
| `NEVER` | требует отсутствие транзакции, иначе исключение |

<details>
<summary>`REQUIRES_NEW` vs `NESTED`: в чём практическая разница?</summary>

`REQUIRES_NEW` — отдельная транзакция. Она коммитится, даже если внешняя потом
откатится; и наоборот, её откат не откатывает внешнюю (но внешняя может
продолжить). `NESTED` — savepoint: откат внутренней части возвращает внешнюю к
точке savepoint, внешняя может закоммититься. `NESTED` поддерживается не всеми
менеджерами/БД; `DataSourceTransactionManager` поддерживает.
</details>

<details>
<summary>Почему `REQUIRES_NEW` может исчерпать connection pool?</summary>

Внешняя транзакция держит соединение, внутренняя REQUIRES_NEW берёт **второе**
из пула. При большой вложенности/параллелизме пул кончается, и потоки ждут
соединение, которое не освободится, пока ждёт внешняя. Это классический
pool exhaustion.
</details>

<details>
<summary>Что такое `UnexpectedRollbackException`?</summary>

Внутренний `REQUIRED` метод пометил общую транзакцию rollback-only (например,
бросил исключение), внешний поймал исключение и попытался commit. Spring
обнаруживает rollback-only и бросает `UnexpectedRollbackException`. Лечение:
`REQUIRES_NEW`/`NESTED` для независимой части или не глотать исключение.
</details>

## Оптимистичные и пессимистичные блокировки

- **Pessimistic**: `SELECT ... FOR UPDATE`, блокируем строку на время
  транзакции. Просто, но снижает конкурентность и риск deadlock.
- **Optimistic**: версия в строке (`@Version`), `UPDATE ... WHERE version = ?`.
  Если 0 строк — конфликт, retry. Хорошо для редких конфликтов.

```sql
update accounts
set balance = ?, version = version + 1
where id = ? and version = ?;
```

<details>
<summary>Когда optimistic locking лучше pessimistic?</summary>

Когда конфликты редки, транзакции короткие, а ждать блокировку дорого. При
высокой конкуренции за одну строку optimistic даёт много retry; pessimistic
может быть предсказуемее.
</details>

## Идемпотентность

- уникальный ключ/idempotency key;
- `INSERT ... ON CONFLICT DO NOTHING`;
- таблица обработанных сообщений;
- статус операции + повторное чтение результата.

Идемпотентность — обязательное условие для retry. Без неё повтор после таймаута
может списать деньги дважды.

## Распределённые транзакции

- **2PC** — блокирующий, сложный, редко в микросервисах;
- **Saga** — последовательность локальных транзакций с компенсациями;
- **Outbox** — атомарно пишем бизнес-данные и событие в одну БД, отдельный
  publisher отправляет в Kafka; at-least-once + идемпотентный consumer.

<details>
<summary>Почему outbox надёжнее «двойной записи»?</summary>

Если писать в БД и отправлять в Kafka отдельно, между операциями может упасть
процесс: данные есть, события нет, или наоборот. Outbox пишет бизнес-строку и
событие в одной локальной транзакции; publisher повторяет отправку. Получаем
at-least-once и идемпотентность на потребителе.
</details>

## Лабы

- `data/.../tx/IsolationLab.java` — non-repeatable read и phantom на
  `READ_COMMITTED`/`REPEATABLE_READ`.
- `data/.../tx/LockingLab.java` — lost update, write skew, savepoint,
  атомарный инкремент.

Тесты: `IsolationLabTest`, `LockingLabTest`.

## Вопросы на собесе

1. Перечислите аномалии и уровни изоляции.
2. Как воспроизвести lost update?
3. Что такое write skew и почему Repeatable read его не спасает?
4. Как PostgreSQL реализует MVCC?
5. Зачем VACUUM и что будет без него?
6. `FOR UPDATE` vs `FOR NO KEY UPDATE`?
7. Где использовать `SKIP LOCKED`?
8. Как возникает deadlock и как его лечить?
9. `REQUIRED` vs `REQUIRES_NEW` vs `NESTED`?
10. Почему `REQUIRES_NEW` может уронить пул?
11. Как сделать retry безопасным?
12. Outbox vs 2PC?

<details>
<summary>Ответы кратко</summary>

1. Dirty, non-repeatable, phantom, read skew, lost update, write skew,
   serialization anomaly; уровни — RU, RC, RR, Serializable.
2. Две транзакции читают 100, обе пишут 200; итог 200 вместо 300. Нужен lock
   или версия.
3. Две транзакции читают условие, меняют разные строки, вместе нарушают
   инвариант. RR snapshot не видит изменений друг друга; нужен Serializable или
   явная блокировка условия.
4. Версии строк xmin/xmax, snapshot, old versions до VACUUM.
5. Чистит мёртвые версии, обновляет visibility map/статистику, предотвращает
   bloat и wraparound. Без него — раздувание и деградация.
6. `FOR UPDATE` блокирует больше (включая FK-проверки); `FOR NO KEY UPDATE`
   слабее и достаточно для обычного обновления.
7. Очереди на БД: воркеры берут разные строки, не блокируя друг друга.
8. Цикл ожидания; PostgreSQL убивает одну транзакцию (40P01). Упорядочить
   захват, сократить транзакции, retry.
9. REQUIRED join/create; REQUIRES_NEW отдельная транзакция; NESTED savepoint.
10. Внешняя держит соединение, внутренняя берёт второе; при вложенности пул
    исчерпывается.
11. Идемпотентный ключ/уникальный constraint, повтор с backoff, обработка
    serialization failure/deadlock, не ретраить небезопасные операции.
12. 2PC блокирующий и сложный; outbox — локальная транзакция + асинхронная
    публикация + идемпотентный consumer.
</details>
