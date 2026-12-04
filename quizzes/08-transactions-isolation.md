# Квиз 08. Транзакции, изоляция, блокировки

### 1. Какие аномалии допускает Read committed?

<details>
<summary>Ответ</summary>

Dirty read — нет (в PostgreSQL его вообще нет), non-repeatable read — да,
phantom read — да, lost update — да, write skew — да. Каждый запрос видит
новый снимок на момент начала statement.
</details>

### 2. Что предотвращает Repeatable read в PostgreSQL?

<details>
<summary>Ответ</summary>

Non-repeatable read и phantom read, потому что транзакция видит snapshot на
момент первого запроса. Lost update обычно превращается в serialization
failure. Write skew остаётся возможным.
</details>

### 3. Почему Repeatable read не спасает от write skew?

<details>
<summary>Ответ</summary>

Каждая транзакция видит свой snapshot и не видит изменений другой. Они читают
одно условие, меняют разные строки, и обе успешно коммитятся, нарушая общий
инвариант. Нужен Serializable (SSI) или явная блокировка условия.
</details>

### 4. Как воспроизвести lost update?

<details>
<summary>Ответ</summary>

Две транзакции читают одно значение (100), затем обе пишут новое (200) и
коммитят. Одно обновление затирает другое, итог 200 вместо 300. Лечение:
`select ... for update`, атомарный `update ... set x = x + ?`, версия.
</details>

### 5. Что такое snapshot isolation?

<details>
<summary>Ответ</summary>

Транзакция видит согласованный снимок данных на момент начала (в PostgreSQL —
первого запроса). Это даёт repeatable read и отсутствие фантомов, но не
сериализуемость: возможны write skew и конфликты при записи.
</details>

### 6. Как PostgreSQL реализует MVCC?

<details>
<summary>Ответ</summary>

У строк есть версии с `xmin`/`xmax`; транзакция видит версии, закоммиченные до
её snapshot. UPDATE создаёт новую версию, старые чистятся VACUUM. Читатели не
блокируют писателей, писатели не блокируют читателей.
</details>

### 7. Зачем нужен VACUUM?

<details>
<summary>Ответ</summary>

Удаляет мёртвые версии строк, обновляет visibility map и статистику,
предотвращает bloat и transaction ID wraparound. Без него таблицы/индексы
раздуваются, а производительность падает.
</details>

### 8. `FOR UPDATE` vs `FOR NO KEY UPDATE`?

<details>
<summary>Ответ</summary>

`FOR UPDATE` — сильная блокировка, блокирует другие `FOR UPDATE`, `FOR NO KEY
UPDATE`, `FOR SHARE`, `FOR KEY SHARE`. `FOR NO KEY UPDATE` слабее: не блокирует
`FOR KEY SHARE` (FK-проверки). Для обычного обновления часто достаточно
`FOR NO KEY UPDATE`.
</details>

### 9. Когда использовать `SKIP LOCKED`?

<details>
<summary>Ответ</summary>

Для очередей на БД: несколько воркеров выбирают задачи
`FOR UPDATE SKIP LOCKED LIMIT 1`, каждый берёт свободную строку, не ожидая
занятые. Не подходит, если нужна строгая обработка всех строк в порядке.
</details>

### 10. Как PostgreSQL обрабатывает deadlock?

<details>
<summary>Ответ</summary>

Detects цикл и прерывает одну транзакцию с SQLState `40P01`
(`deadlock_detected`). Приложение должно повторить транзакцию. Профилактика —
детерминированный порядок захвата и короткие транзакции.
</details>

### 11. Что означает SQLState `40001`?

<details>
<summary>Ответ</summary>

Serialization failure (could not serialize access due to concurrent update /
read/write dependencies). Возникает при Serializable/Repeatable read конфликте.
Транзакцию нужно повторить целиком.
</details>

### 12. `REQUIRED` vs `REQUIRES_NEW` vs `NESTED`.

<details>
<summary>Ответ</summary>

`REQUIRED` — join существующей или новая. `REQUIRES_NEW` — приостановить
внешнюю и открыть независимую. `NESTED` — savepoint внутри внешней; откат
внутренней части не откатывает внешнюю. Без внешней NESTED ведёт себя как
REQUIRED.
</details>

### 13. Почему `REQUIRES_NEW` может исчерпать пул соединений?

<details>
<summary>Ответ</summary>

Внешняя транзакция держит соединение, внутренняя REQUIRES_NEW берёт второе.
При массовых вызовах пул кончается, потоки ждут соединение, которое не
освободится до конца внешней. Это выглядит как зависание без высокой нагрузки.
</details>

### 14. Что такое `UnexpectedRollbackException`?

<details>
<summary>Ответ</summary>

Внутренний REQUIRED-метод пометил общую транзакцию rollback-only, внешний
поймал исключение и попытался commit. Spring не может закоммитить и бросает
исключение. Решение: не глотать исключение, выделить независимую часть через
REQUIRES_NEW/NESTED.
</details>

### 15. Optimistic vs pessimistic locking.

<details>
<summary>Ответ</summary>

Pessimistic (`FOR UPDATE`) блокирует строку и ждёт; просто, но снижает
конкурентность и риск deadlock. Optimistic (`@Version`) проверяет версию при
записи; при конфликте — retry. Хорош при редких конфликтах и коротких
транзакциях.
</details>

### 16. Как сделать retry безопасным?

<details>
<summary>Ответ</summary>

Операция должна быть идемпотентной: уникальный ключ, `ON CONFLICT`, таблица
обработанных сообщений, идемпотентный API. Retry — с backoff/jitter, только для
retryable-ошибок (40001, 40P01, таймауты), с лимитом и метрикой.
</details>

### 17. Почему нельзя держать транзакцию во время HTTP-вызова?

<details>
<summary>Ответ</summary>

Транзакция держит соединение и блокировки; внешний вызов может быть медленным
или зависнуть, что приведёт к таймаутам, росту пула, блокировкам и deadlock.
Лучше вынести вызов до/после транзакции, использовать outbox/saga.
</details>

### 18. Outbox vs 2PC.

<details>
<summary>Ответ</summary>

2PC — синхронный, блокирующий, сложный в эксплуатации; подходит для
распределённых транзакций с XA, но редко в микросервисах. Outbox — локальная
транзакция пишет данные и событие, publisher асинхронно отправляет, consumer
идемпотентен. Итог — at-least-once без распределённого лока.
</details>
