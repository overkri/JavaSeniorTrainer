# Квиз 12. Kafka, кэш, устойчивость

### 1. Как Kafka гарантирует порядок?

<details>
<summary>Ответ</summary>

Только внутри партиции. Сообщения с одинаковым ключом попадают в одну
партицию (hash), поэтому порядок по ключу сохраняется. Глобальный порядок
потребовал бы одной партиции и убил бы масштабирование.
</details>

### 2. at-least-once vs exactly-once.

<details>
<summary>Ответ</summary>

At-least-once: commit после обработки, возможны дубли. Exactly-once: транзакции
Kafka + идемпотентный consumer; для side effects вне Kafka (БД, HTTP) всё равно
нужна идемпотентность/outbox.
</details>

### 3. Как избежать дублей при повторной доставке?

<details>
<summary>Ответ</summary>

Идемпотентный ключ/event id, таблица обработанных сообщений, уникальный
constraint, `INSERT ... ON CONFLICT`, проверка статуса операции. Consumer
должен быть идемпотентным по бизнес-ключу, а не по offset.
</details>

### 4. Зачем нужен outbox?

<details>
<summary>Ответ</summary>

Чтобы атомарно записать бизнес-данные и событие в одной локальной транзакции.
Отдельный publisher отправляет событие в Kafka и повторяет при сбое. Это
устраняет «двойную запись» и даёт at-least-once без 2PC.
</details>

### 5. Почему consumer вызывает rebalance?

<details>
<summary>Ответ</summary>

Consumer не успел сделать poll за `max.poll.interval.ms`, упал, изменилась
подписка/число партиций. Координатор перераспределяет партиции. Лечение —
меньше `max.poll.records`, быстрее обработка, cooperative sticky.
</details>

### 6. Что такое cache stampede?

<details>
<summary>Ответ</summary>

При истечении/промахе ключа много потоков одновременно идут в БД и грузят одно
и то же. Лечение: single-flight, distributed lock, probabilistic early
expiration, jitter.
</details>

### 7. Penetration vs avalanche.

<details>
<summary>Ответ</summary>

Penetration — запросы к несуществующим ключам, которые всегда идут в БД
(negative cache, bloom). Avalanche — массовое истечение TTL у многих ключей
одновременно, нагрузка на БД (jitter TTL, прогрев).
</details>

### 8. Как работает circuit breaker?

<details>
<summary>Ответ</summary>

Closed пропускает запросы и считает ошибки. При превышении порога → Open:
сразу fallback/ошибка, downstream не добивается. Через timeout → Half-open:
пробные запросы; успех → Closed, ошибка → Open.
</details>

### 9. Почему retry без jitter опасен?

<details>
<summary>Ответ</summary>

Все клиенты повторяют синхронно, создавая новый пик нагрузки на уже упавший
сервис (retry storm). Jitter размазывает повторы; backoff снижает частоту.
</details>

### 10. Как реализовать rate limiter?

<details>
<summary>Ответ</summary>

Token bucket или leaky bucket. В одном узле — in-memory с synchronized/atomic;
в кластере — Redis + Lua для атомарности. Учитывайте burst, fairness и
распределённые часы.
</details>

### 11. Что такое fencing token?

<details>
<summary>Ответ</summary>

Монотонно растущий номер владельца блокировки. Если старый владелец потерял
лок и пытается писать, storage отклоняет запись с меньшим токеном. Защита от
«зомби-владельца» при partition.
</details>

### 12. Почему Kafka producer с `acks=1` может потерять данные?

<details>
<summary>Ответ</summary>

Лидер подтвердил запись, но упал до репликации на follower. Новая реплика
может не иметь этих данных. Для durability — `acks=all` +
`min.insync.replicas` и достаточный replication factor.
</details>

### 13. Что такое consumer lag и почему важен per-partition?

<details>
<summary>Ответ</summary>

Разница между последним доступным offset и committed. Общий lag может скрывать
перекос: одна партиция отстаёт, остальные догнали. Смотрите per-partition и
время обработки.
</details>

### 14. Зачем нужен DLQ?

<details>
<summary>Ответ</summary>

Чтобы «ядовитое» сообщение не блокировало партицию бесконечно. После N retry
оно уходит в DLQ, алертится и разбирается вручную. DLQ должна быть
идемпотентной и иметь retention.
</details>

### 15. Что важнее: timeout или retry?

<details>
<summary>Ответ</summary>

Оба, но timeout — первичен: без него поток/соединение висит, retry не сработает.
Таймаут должен быть меньше общего SLA, retry — с backoff/jitter и лимитом, только
для идемпотентных операций.
</details>
