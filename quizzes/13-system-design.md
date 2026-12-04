# Квиз 13. System design и инциденты

### 1. С чего начать ответ на system design?

<details>
<summary>Ответ</summary>

С уточнения: functional/non-functional требования, RPS, latency, объём данных,
consistency, availability, регионы, SLA. Затем оценка масштаба, API, модель
данных, high-level, deep dive, отказы и trade-offs.
</details>

### 2. Как оценить capacity для 10k RPS?

<details>
<summary>Ответ</summary>

QPS × размер записи × retention — storage; QPS × размер ответа — bandwidth;
Little's law — concurrent requests; число партиций — throughput / ёмкость
партиции. Учесть пик ×2–5, реплики, индексы, сжатие.
</details>

### 3. Когда выбирать SQL, а когда NoSQL?

<details>
<summary>Ответ</summary>

SQL — транзакции, join, строгая схема, consistency. NoSQL — гибкая схема,
горизонтальный масштаб, specific access patterns (KV/document/wide-column).
Часто polyglot: PostgreSQL для бизнес-данных, Redis для кэша, Kafka для логов.
</details>

### 4. Как обеспечить идемпотентность API?

<details>
<summary>Ответ</summary>

Idempotency-Key в заголовке + таблица ключей/результатов, уникальный constraint,
upsert, проверка статуса операции. Повтор с тем же ключом возвращает тот же
результат, не выполняя операцию дважды.
</details>

### 5. Зачем outbox в system design?

<details>
<summary>Ответ</summary>

Чтобы атомарно обновить БД и опубликовать событие. Пишем событие в outbox в
той же транзакции, отдельный publisher отправляет в Kafka и повторяет.
Получаем at-least-once без 2PC; consumer идемпотентен.
</details>

### 6. Как шардировать данные и не получить hotspot?

<details>
<summary>Ответ</summary>

Выбирать ключ с высокой кардинальностью и равномерным распределением; избегать
«знаменитых» ключей; составной shard key; consistent hashing; реплики для
чтения; мониторинг per-shard нагрузки и rebalancing.
</details>

### 7. Что означает CAP на практике?

<details>
<summary>Ответ</summary>

При сетевом разделении система выбирает consistency или availability для
конкретной операции. Нужно описать, что отказывает, какая деградация допустима
и как восстанавливаемся. «Выберем CP» без этого — неполный ответ.
</details>

### 8. Как защитить систему от cache stampede?

<details>
<summary>Ответ</summary>

Single-flight/lock на ключ, jitter TTL, probabilistic early expiration, прогрев,
негативный кэш, ограничение concurrent requests к БД. В распределённой
системе — Redis lock с fencing/осторожностью.
</details>

### 9. Как предотвратить retry storm?

<details>
<summary>Ответ</summary>

Backoff + jitter, лимит попыток, circuit breaker, timeout меньше SLA, retry
только идемпотентных операций, load shedding, бюджет retry и метрики.
</details>

### 10. Latency выросла, CPU низкий. С чего начать?

<details>
<summary>Ответ</summary>

С трейсов: где время — БД, HTTP, очередь, lock. Затем thread dump (BLOCKED/
WAITING, пулы), метрики пулов/БД, GC-паузы, wall-clock профиль. Проверить
retry/DNS/connection pool.
</details>

### 11. Пул соединений исчерпан. Что делать?

<details>
<summary>Ответ</summary>

Метрики Hikari (active/idle/wait), thread dump, `pg_stat_activity`. Искать
долгие транзакции, `REQUIRES_NEW`, утечки соединений, медленные запросы.
Краткосрочно — увеличить пул/таймауты, но лечить причину.
</details>

### 12. Как ответить на «давайте сделаем микросервисы»?

<details>
<summary>Ответ</summary>

Спросить, какую проблему решаем: независимый деплой, масштабирование команд,
изоляция отказов? Сравнить с модульным монолитом. Микросервисы добавляют
сеть, распределённые транзакции, observability, эксплуатацию. Решение — по
организационным и масштабным границам.
</details>

### 13. Как определить SLO для нового сервиса?

<details>
<summary>Ответ</summary>

Выбрать SLI (success rate, latency p99), цель (например, 99.9% за 30 дней),
окно, error budget. Согласовать с бизнесом и downstream. Измерять, а не
декларировать; пересматривать после инцидентов.
</details>

### 14. Как выбрать retention для данных/логов?

<details>
<summary>Ответ</summary>

По требованиям бизнеса/закона и стоимости: горячие данные — быстро, холодные —
в дешёвое хранилище, логи — 7–30 дней, аудит — годы. Учитывать GDPR/удаление,
бэкапы, сжатие.
</details>

### 15. Consistency vs latency: как объяснить trade-off?

<details>
<summary>Ответ</summary>

Синхронная репликация/консенсус дают свежие данные, но добавляют задержку и
зависят от кворума. Асинхронная — быстрее и доступнее, но возможна stale
read. Выбор зависит от операции: деньги — строже, лента/аналитика — можно
eventual.
</details>
