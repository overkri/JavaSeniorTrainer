# 12. Kafka, кэш и устойчивость

## Зачем это на собесе

Сеньор проектирует не только «счастливый путь», но и поведение при сбоях:
потеря сообщения, повтор, лаг, лавина retry, холодный кэш, недоступный
downstream. Это блок про **надёжность**, а не про API Kafka.

## Kafka: база

- **topic** — логическое имя; **partition** — упорядоченный лог;
- **offset** — позиция в партиции;
- **consumer group** — набор consumers, делящих партиции;
- **replication factor** — копии; **ISR** — синхронные реплики;
- **leader/follower** — чтение/запись через лидера;
- порядок гарантирован **только внутри партиции**;
- ключ сообщения определяет партицию (hash), поэтому одинаковые ключи идут в
  одну партицию и сохраняют порядок;
- retention (время/размер) или compaction (последнее значение по ключу).

<details>
<summary>Почему в Kafka нельзя гарантировать глобальный порядок?</summary>

Партиции — независимые логи, consumer groups читают их параллельно. Глобальный
порядок потребовал бы одной партиции, что убивает масштабирование. Порядок
гарантируется только в пределах партиции; ключ помогает направить связанные
сообщения в одну партицию.
</details>

### Producer

- `acks=0/1/all` — компромисс скорость/надёжность; `all` + `min.insync.replicas`
  для durability;
- `enable.idempotence=true` — защита от дублей при retry в рамках сессии;
- `transactional.id` + transactions — атомарная запись в несколько партиций;
- `linger.ms`/`batch.size` — throughput vs latency;
- retries + delivery timeout.

### Consumer

- `enable.auto.commit=false` и ручной commit после обработки;
- `max.poll.records`/`max.poll.interval.ms` — не отдавайте слишком много работы;
- rebalance: cooperative sticky уменьшает stop-the-world;
- `auto.offset.reset=earliest/latest` — что делать без offset;
- lag = разница между последним offset и committed; мониторьте по партициям.

<details>
<summary>Почему consumer может «застрять» и вызвать rebalance?</summary>

Если обработка пачки дольше `max.poll.interval.ms`, consumer не успевает
сделать poll, координатор считает его мёртвым и запускает rebalance. Лечение:
уменьшить `max.poll.records`, вынести долгую работу, увеличить интервал
осознанно.
</details>

## Delivery semantics

- **at-most-once** — commit до обработки; можно потерять;
- **at-least-once** — commit после обработки; можно получить дубль;
- **exactly-once** — транзакции Kafka + идемпотентный consumer; в масштабах
  системы всё равно нужна идемпотентность.

<details>
<summary>Что означает exactly-once в Kafka и почему это не «магия»?</summary>

Для producer/consumer внутри Kafka транзакции дают атомарность offset+output.
Но side effects (БД, HTTP, email) не входят в транзакцию Kafka. End-to-end
exactly-once достигается идемпотентностью consumer'а и/или транзакционным
outbox, а не только настройкой Kafka.
</details>

## Outbox и CDC

Проблема «двойной записи»: записали в БД, упали до отправки в Kafka. Outbox:

1. В одной локальной транзакции пишем бизнес-строку и событие в `outbox`.
2. Отдельный publisher читает outbox и отправляет в Kafka.
3. После успешной отправки помечает `sent`.
4. Consumer идемпотентен (dedup по event id).

CDC (Debezium) читает WAL и публикует изменения без polling outbox. Плюс —
меньше кода; минус — сложнее эксплуатация и схема событий.

<details>
<summary>Почему outbox лучше «просто отправить в Kafka после commit»?</summary>

Между commit и отправкой процесс может упасть: данные есть, события нет.
Outbox делает запись события частью той же транзакции, а publisher
гарантирует at-least-once. Дубли закрываются идемпотентным consumer'ом.
</details>

## Retry, DLQ, poison messages

- retry только для retryable-ошибок (таймауты, 5xx, 429);
- exponential backoff + jitter;
- лимит попыток и DLQ;
- poison message — сообщение, которое всегда падает; не блокируйте партицию
  бесконечно;
- идемпотентность обязательна, иначе retry = дубли.

<details>
<summary>Почему retry без jitter — плохо?</summary>

Все клиенты повторяют одновременно, создавая «retry storm» и новый пик
нагрузки. Jitter размазывает повторы по времени. Плюс нужен circuit breaker,
чтобы не добивать упавший downstream.
</details>

## Кэширование

Паттерны:

- **cache-aside** — приложение читает кэш, при промахе — БД и запись в кэш;
- **read-through** — кэш сам загружает;
- **write-through** — пишем в кэш и БД синхронно;
- **write-behind** — пишем в кэш, асинхронно в БД (риск потери).

Проблемы:

- **stampede** — много потоков одновременно грузят один ключ; лечение:
  single-flight, locks, probabilistic early expiration;
- **penetration** — запросы к несуществующим ключам; negative cache, bloom;
- **avalanche** — одновременное истечение многих ключей; jitter TTL;
- **hot key** — один ключ нагружает один shard; локальный кэш, реплики;
- **consistency** — кэш может отдавать stale; TTL/инвалидация.

<details>
<summary>Как работает single-flight cache?</summary>

На промахе только один поток/узел вызывает loader, остальные ждут его
результат. Успех кэшируется, ошибка — нет (следующий вызов retry). Это защита
от stampede. Лаб `m12.ex1`.
</details>

### Redis

- структуры: string, hash, list, set, zset, stream, bitmap, HyperLogLog;
- expiration, eviction policies (`allkeys-lru`, `volatile-ttl`, ...);
- persistence: RDB/AOF, trade-offs;
- cluster: sharding по hash slots, hot key;
- Lua — атомарные скрипты;
- distributed lock: `SET key value NX PX`, освобождение по value (Lua);
  Redlock имеет критику при partition; для критичных локов — БД/consensus.

<details>
<summary>Почему distributed lock на Redis опасен?</summary>

При сетевом разделении/задержке владелец может потерять лок, а другой его
получить; «защита» становится иллюзией. Нужны fencing tokens, TTL, проверка
владения, а для критичных инвариантов — БД с уникальностью/транзакцией.
</details>

## Устойчивость

- **timeout** на каждый внешний вызов, меньше общего SLA;
- **retry** с backoff+jitter, только идемпотентные операции;
- **circuit breaker** — closed/open/half-open, не добивать упавший сервис;
- **bulkhead** — изолировать пулы/потоки по зависимостям;
- **backpressure** — ограничить очередь, вернуть 429/503;
- **load shedding** — отбрасывать низкоприоритетные запросы;
- **graceful degradation** — кэш/заглушка/частичный ответ.

<details>
<summary>Как работают состояния circuit breaker?</summary>

Closed — пропускает запросы, считает ошибки. При превышении порога → Open —
сразу возвращает ошибку/fallback, не вызывая downstream. Через timeout →
Half-open — пропускает пробные запросы; успех → Closed, ошибка → Open.
</details>

## Лабы

- `platform/.../resilience/SingleFlightCache.java` — stampede.
- `platform/.../resilience/TokenBucket.java` — rate limiter.

Тесты: `SingleFlightCacheTest`, `TokenBucketTest`.

## Вопросы на собесе

1. Как Kafka гарантирует порядок и почему не глобально?
2. at-least-once vs exactly-once.
3. Как избежать дублей при retry?
4. Зачем outbox и чем он лучше 2PC?
5. Почему consumer вызывает rebalance?
6. Что такое cache stampede и как лечить?
7. Чем penetration отличается от avalanche?
8. Как работает circuit breaker?
9. Почему retry без jitter опасен?
10. Как реализовать rate limiter?

<details>
<summary>Ответы кратко</summary>

1. Порядок внутри партиции; ключ направляет связанные сообщения в одну.
   Глобальный порядок = одна партиция, не масштабируется.
2. At-least-once — возможны дубли; exactly-once — транзакции/идемпотентность,
   но side effects вне Kafka всё равно требуют идемпотентности.
3. Идемпотентный ключ, dedup-таблица, `ON CONFLICT`, уникальный constraint.
4. Outbox пишет данные и событие в одной локальной транзакции; 2PC блокирующий
   и сложный, редко в микросервисах.
5. Долгая обработка > `max.poll.interval.ms`, падение consumer, изменение
   подписки/партиций.
6. Много потоков грузят один ключ; single-flight/lock/early expiration.
7. Penetration — запросы к несуществующим ключам; avalanche — массовое
   истечение TTL и нагрузка на БД.
8. Closed/Open/Half-open с порогом ошибок и таймаутом.
9. Все повторяют одновременно → новый пик; jitter размазывает.
10. Token bucket/leaky bucket; in-memory или Redis/Lua; учитывать distributed
    rate limiting.
</details>
