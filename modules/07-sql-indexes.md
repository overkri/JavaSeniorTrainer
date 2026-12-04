# 07. SQL и индексы

## Зачем это на собесе

Сеньор проводит больше времени в БД, чем в IDE. На собеседовании дают медленный
запрос и просят:
- прочитать `EXPLAIN`;
- предложить индекс;
- объяснить, почему индекс не используется;
- переписать пагинацию/join.

Это блок, где видно, работал ли человек с реальными данными, а не только с
Hibernate.

## B-tree: база

Индекс B-tree — сбалансированное дерево, где листья содержат ключи и ссылки на
heap-строки. Высота обычно 2–4, поэтому поиск по ключу — несколько page read.

Свойства, которые важно помнить:

- индекс ускоряет чтение, но замедляет запись (каждая вставка/обновление
  обновляет индекс);
- низкая селективность (например, `is_active`) — плохой кандидат для отдельного
  индекса;
- порядок колонок в composite-индексе критичен;
- индекс может покрыть запрос (index-only scan), если все нужные колонки есть
  в индексе;
- в PostgreSQL индекс не хранит видимость строки; index-only scan использует
  visibility map, поэтому нужен `VACUUM`.

### Composite index

Правило: **равенства → диапазон → сортировка**.

```sql
create index idx_orders_customer_created
    on orders (customer_id, created_at desc);
```

Индекс работает для:

- `where customer_id = ?`
- `where customer_id = ? and created_at > ?`
- `where customer_id = ? order by created_at desc`

Не работает для `where created_at > ?` без `customer_id` (нет левого префикса).

<details>
<summary>Почему индекс `(a, b)` не помогает запросу `where b = ?`?</summary>

B-tree упорядочен сначала по `a`, потом по `b`. Без `a` невозможно отрезать
диапазон; СУБД придётся читать весь индекс или делать seq scan. Иногда есть
index skip scan (Oracle/MySQL 8+), но в PostgreSQL это не гарантия.
</details>

### Покрывающий индекс

```sql
create index idx_orders_covering
    on orders (customer_id) include (total, status);
```

Если все колонки запроса есть в индексе, возможен index-only scan. В PostgreSQL
для этого нужен visibility map (после `VACUUM`).

### Частичные и expression-индексы

```sql
create index idx_active_orders on orders (created_at) where status = 'ACTIVE';
create index idx_customer_email_lower on customers (lower(email));
```

Частичный индекс меньше и быстрее, если запрос всегда фильтрует по условию.
Expression-индекс нужен, если запрос использует функцию; иначе обычный индекс
по колонке не применится.

### Другие типы

- **GIN** — полнотекст, JSONB, массивы;
- **GiST** — геометрия, диапазоны;
- **BRIN** — очень большие таблицы с корреляцией (timestamp-логи);
- **hash** — только равенство, редко нужен.

## EXPLAIN: как читать

```sql
explain (analyze, buffers, verbose)
select ...
```

Что смотреть:

- **node type**: Seq Scan, Index Scan, Index Only Scan, Bitmap Heap Scan,
  Nested Loop, Hash Join, Merge Join, Sort, Aggregate;
- **cost=startup..total** — оценка планировщика (не время);
- **rows** — оценка кардинальности; сравнивайте с actual rows;
- **actual time=... rows=... loops=...** — реальное время на loop;
- **buffers=shared hit/read** — сколько страниц из кэша/диска;
- **Filter/Index Cond/Rows Removed by Filter** — сколько отфильтровано.

<details>
<summary>Почему `actual time` может быть меньше `cost`?</summary>

`cost` — условные единицы планировщика, не миллисекунды. Они зависят от
`seq_page_cost`, `random_page_cost`, `cpu_tuple_cost` и статистики. Сравнивайте
план с планом, а не cost с временем.
</details>

### Seq Scan vs Index Scan

Seq Scan — последовательное чтение всех страниц. Он может быть **лучше**
индекса, если:

- таблица маленькая;
- нужно прочитать большую долю строк (например, >5–10%);
- индекс не покрывает запрос и random I/O дороже;
- статистика считает, что так дешевле.

Не «оптимизируйте» запрос, пока не посмотрели план и реальные строки.

### Почему индекс не используется

1. Функция/каст над колонкой: `where date(created_at) = ...` — нужен
   expression-индекс или переписать условие.
2. `like '%text%'` — нет левого префикса; нужен GIN/trigram.
3. Низкая селективность — планировщик выбирает seq scan.
4. Устаревшая статистика — `ANALYZE`.
5. Несовпадение типов — неявный каст.
6. `OR` по разным колонкам — иногда нужен bitmap or/union.
7. Composite-индекс без левого префикса.
8. Таблица маленькая — индекс не нужен.
9. Высокая корреляция — BRIN/seq scan может быть лучше.
10. Индекс «сломан»/невалиден или не тот тип.

## JOIN

- **Nested Loop** — для маленьких выборок и индексированного join; O(N*M) без
  индекса;
- **Hash Join** — для больших выборок без индекса; строит hash-таблицу;
- **Merge Join** — для отсортированных входов; часто после Sort.

Смотрите `rows` и `loops`: Nested Loop с большим `loops` и Seq Scan внутри —
классический N+1 на уровне SQL.

<details>
<summary>Как выглядит N+1 в плане запроса?</summary>

Nested Loop с внутренним Index Scan/Seq Scan, который выполняется много раз
(`loops` большое). В логах — много одинаковых запросов. В ORM — ленивые
коллекции. Лечение: join fetch/entity graph/батчинг/DTO.
</details>

## Пагинация

### OFFSET

```sql
select * from orders order by created_at desc limit 20 offset 100000;
```

PostgreSQL всё равно прочитает и пропустит 100000 строк. Чем глубже страница,
тем медленнее. Плюс при вставках между страницами возможны дубли/пропуски.

### Keyset (cursor)

```sql
select *
from orders
where (created_at, id) < (?, ?)
order by created_at desc, id desc
limit 20;
```

Нужен стабильный уникальный tie-breaker (`id`), иначе строки с одинаковым
`created_at` потеряются. Индекс `(created_at, id)` делает запрос быстрым на
любой глубине. Это и есть лаб `m07.ex1`.

## Полезные приёмы

- `EXISTS` vs `IN`: `NOT IN` с NULL возвращает пусто; `NOT EXISTS` безопаснее.
- `count(*)` в PostgreSQL читает таблицу/индекс; для больших таблиц — оценки
  (`reltuples`) или отдельный счётчик.
- `select *` мешает covering index и тянет лишнее.
- `ORDER BY` без индекса — Sort с `work_mem`; при больших объёмах — disk spill.
- `LIMIT` без `ORDER BY` — недетерминированный результат.
- `UPDATE ... RETURNING` — атомарно вернуть изменённые строки.
- `INSERT ... ON CONFLICT` — upsert и идемпотентность.

## Лаб

`data/.../sql/OrderQueryDao.java` — keyset-пагинация по `(created_at, id)`.
Тесты: `OrderQueryDaoTest` (25 строк, ties по timestamp, 4 строки на страницу).

## Вопросы на собесе

1. Как устроен B-tree индекс?
2. Почему порядок колонок в composite-индексе важен?
3. Что такое covering index и index-only scan?
4. Почему индекс может не использоваться?
5. Seq Scan всегда плохо?
6. Как читать EXPLAIN ANALYZE?
7. Чем Nested Loop отличается от Hash Join?
8. Почему OFFSET-пагинация медленная?
9. Как работает keyset-пагинация и что нужно для стабильности?
10. `NOT IN` vs `NOT EXISTS`?

<details>
<summary>Ответы кратко</summary>

1. Сбалансированное дерево, листья — ключи + ссылки на строки; поиск O(log n),
   диапазоны — sequential scan по листьям.
2. Индекс упорядочен по первому столбцу, затем второму; без левого префикса
   диапазон не отрезается.
3. Индекс содержит все нужные колонки (include/все колонки), запрос может
   ответить только из индекса; в PostgreSQL нужен visibility map.
4. Функция над колонкой, leading wildcard, низкая селективность, устаревшая
   статистика, несовпадение типов, composite без префикса, маленькая таблица.
5. Нет, для большой доли строк/маленьких таблиц seq scan дешевле random I/O.
6. Смотреть node type, actual time, rows vs estimate, loops, buffers,
   rows removed by filter.
7. Nested Loop — для каждой внешней строки ищет внутренние (хорош с индексом);
   Hash Join — строит hash и проходит большие наборы.
8. БД читает и пропускает offset строк; глубина страницы растёт → время растёт.
9. Сравнение `(created_at, id)` с курсором; нужен уникальный tie-breaker и
   индекс по этим колонкам.
10. `NOT IN` с NULL в подзапросе вернёт пусто; `NOT EXISTS` корректно работает
    с NULL и часто лучше оптимизируется.
</details>
