# Квиз 07. SQL и индексы

### 1. Почему индекс `(customer_id, created_at)` не помогает `where created_at > ?`?

<details>
<summary>Ответ</summary>

B-tree упорядочен сначала по `customer_id`, потом по `created_at`. Без левого
префикса (`customer_id`) нельзя отрезать диапазон; PostgreSQL, скорее всего,
сделает seq scan или пройдёт весь индекс.
</details>

### 2. В каком порядке ставить колонки в composite-индекс?

<details>
<summary>Ответ</summary>

Сначала колонки равенства, затем диапазон/сортировка. Например,
`(customer_id, created_at desc)` для `where customer_id = ? order by created_at desc`.
Но всё зависит от запросов: индекс проектируется под конкретные предикаты.
</details>

### 3. Что такое covering index?

<details>
<summary>Ответ</summary>

Индекс, который содержит все колонки, нужные запросу, поэтому СУБД может
ответить из индекса без чтения heap (index-only scan). В PostgreSQL —
`include (...)` или все колонки в ключе; нужен visibility map.
</details>

### 4. Почему `where lower(email) = ?` не использует обычный индекс по email?

<details>
<summary>Ответ</summary>

Индекс построен по исходному значению, а предикат — по результату функции.
Нужен expression-индекс `on customers (lower(email))` или переписать запрос.
</details>

### 5. Seq Scan — это всегда плохо?

<details>
<summary>Ответ</summary>

Нет. Для маленьких таблиц или чтения большой доли строк seq scan дешевле
random I/O по индексу. Планировщик выбирает его по стоимости; смотрите план и
реальные строки, а не только слово Seq Scan.
</details>

### 6. Что означает `loops` в EXPLAIN ANALYZE?

<details>
<summary>Ответ</summary>

Сколько раз узел выполнялся. Для Nested Loop внутренний узел может выполняться
много раз; `actual time` указано на один loop. Большое `loops` + Seq Scan —
признак N+1/дорогого join.
</details>

### 7. Почему `OFFSET 100000` медленный?

<details>
<summary>Ответ</summary>

БД читает и пропускает offset строк, даже если они не нужны. Стоимость растёт
с глубиной. Keyset-пагинация по индексу читает только нужный диапазон.
</details>

### 8. Что нужно для стабильной keyset-пагинации?

<details>
<summary>Ответ</summary>

Уникальный tie-breaker (обычно `id`) и индекс по `(created_at, id)`. Сравнение
должно быть row-value: `(created_at, id) < (?, ?)`, иначе строки с одинаковым
timestamp теряются/дублируются.
</details>

### 9. Чем Nested Loop отличается от Hash Join?

<details>
<summary>Ответ</summary>

Nested Loop для каждой внешней строки ищет совпадения во внутреннем наборе
(хорош с индексом на маленьких выборках). Hash Join строит хэш-таблицу по
меньшему набору и проходит больший; хорош для больших выборок без индекса.
</details>

### 10. Почему `NOT IN` может вернуть пустой результат?

<details>
<summary>Ответ</summary>

Если в подзапросе есть NULL, сравнение `x NOT IN (..., NULL)` даёт UNKNOWN,
и условие не выполняется. `NOT EXISTS` обрабатывает NULL корректно.
</details>

### 11. Как понять, что индекс устарел/невалиден?

<details>
<summary>Ответ</summary>

Посмотреть статистику (`pg_stat_user_indexes`, `idx_scan`), выполнить `ANALYZE`,
проверить `pg_index.indisvalid`, сравнить план до/после. Индекс может быть
невалиден после неудачной параллельной сборки.
</details>

### 12. Почему `count(*)` может быть медленным?

<details>
<summary>Ответ</summary>

PostgreSQL должен проверить видимость строк (MVCC), поэтому читает таблицу или
индекс. Точный count на большой таблице — дорого; используйте оценки
(`reltuples`), приблизительный count или отдельный счётчик.
</details>

### 13. Что такое index-only scan и почему он не всегда возможен?

<details>
<summary>Ответ</summary>

СУБД отвечает из индекса, не читая heap. Для этого индекс должен покрывать все
колонки, а visibility map должна показывать, что страницы «all-visible» (после
VACUUM). Иначе нужен heap fetch.
</details>

### 14. Как влияет `work_mem` на сортировку?

<details>
<summary>Ответ</summary>

Если Sort не помещается в `work_mem`, он уходит на диск (external merge), что
сильно медленнее. Увеличивать надо осторожно: `work_mem` на операцию/соединение,
а не на сервер целиком.
</details>

### 15. Почему `select *` мешает оптимизации?

<details>
<summary>Ответ</summary>

Тянет лишние колонки, ломает covering index, увеличивает I/O и сеть. Указывайте
только нужные колонки; для проекций — DTO.
</details>
