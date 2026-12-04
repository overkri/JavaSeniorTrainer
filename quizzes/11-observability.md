# Квиз 11. Observability

### 1. Когда использовать логи, а когда метрики?

<details>
<summary>Ответ</summary>

Метрики — для агрегатов, алертов и трендов (RPS, errors, latency). Логи — для
деталей конкретного события/ошибки. Метрики дешевле по объёму, но не расскажут,
что именно случилось с заказом.
</details>

### 2. Как связать лог с трейсом?

<details>
<summary>Ответ</summary>

Добавить trace id/span id в MDC (или структурные поля) через инструментацию.
Тогда из лога можно перейти в трейс и увидеть путь запроса.
</details>

### 3. Почему средняя latency обманчива?

<details>
<summary>Ответ</summary>

Среднее скрывает хвосты. Редкие медленные запросы могут не влиять на average, но
портят UX. Смотрите p95/p99/max и распределение.
</details>

### 4. Почему p99 нельзя усреднять между инстансами?

<details>
<summary>Ответ</summary>

Квантили не аддитивны. Среднее p99 двух узлов — не p99 общей выборки. Нужны
гистограммы/buckets и агрегация по ним; summary-квантили агрегировать нельзя.
</details>

### 5. Что такое cardinality explosion?

<details>
<summary>Ответ</summary>

Рост числа уникальных комбинаций меток (user_id, request_id, сырой URL) →
миллионы временных серий, память, медленные запросы, дорогое хранение.
Ограничивайте метки.
</details>

### 6. SLI, SLO, error budget.

<details>
<summary>Ответ</summary>

SLI — измеряемый показатель (success rate, latency). SLO — целевое значение
(99.9% за 30 дней). Error budget — допустимая доля нарушений; burn rate —
скорость расходования бюджета.
</details>

### 7. Что такое W3C traceparent?

<details>
<summary>Ответ</summary>

Стандартный HTTP-заголовок `00-<trace-id>-<span-id>-<flags>`, передающий
контекст между сервисами. Flags включают sampled. Позволяет связывать spans в
один trace.
</details>

### 8. Head vs tail sampling.

<details>
<summary>Ответ</summary>

Head — решение о семплировании принимается в начале (дешевле, но можно
потерять редкие ошибки). Tail — после завершения запроса, можно сохранить все
ошибки/медленные (нужен collector и буферизация).
</details>

### 9. Как пробросить контекст в пул потоков?

<details>
<summary>Ответ</summary>

Снять snapshot MDC/trace в потоке-отправителе, восстановить в обёртке задачи и
очистить в finally. Либо использовать Micrometer/OTel context propagation и
TaskDecorator.
</details>

### 10. Почему трейс рвётся на асинхронном вызове?

<details>
<summary>Ответ</summary>

Контекст в ThreadLocal не переходит в другой поток. Нужны обёртки executor,
заголовки Kafka/HTTP, реактивный context propagation.
</details>

### 11. Что инструментировать в первую очередь?

<details>
<summary>Ответ</summary>

Входные HTTP/gRPC, исходящие HTTP/DB/Kafka, транзакции, пулы, кэш, ошибки.
Этого достаточно, чтобы найти узкое место; custom spans — для ключевых
бизнес-операций.
</details>

### 12. Почему алерт на CPU > 80% плох?

<details>
<summary>Ответ</summary>

CPU может быть нормой при нагрузке, а проблема — в latency/errors. Алерт на
причину не говорит о пользовательском эффекте и шумит. Лучше SLO burn rate +
диагностические метрики в runbook.
</details>

### 13. Что такое exemplars?

<details>
<summary>Ответ</summary>

Привязка конкретного трейса к точке гистограммы/метрики. Позволяет из графика
latency перейти к конкретному медленному запросу. Prometheus/OpenMetrics
поддерживают exemplars.
</details>

### 14. Чем histogram отличается от summary?

<details>
<summary>Ответ</summary>

Histogram считает buckets и позволяет агрегировать/вычислять квантили на
стороне сервера. Summary считает квантили на клиенте и не агрегируется между
инстансами. Для алертов обычно histogram.
</details>

### 15. Что должно быть в runbook алерта?

<details>
<summary>Ответ</summary>

Симптом, impacto, первые проверки (метрики/логи/трейсы), вероятные причины,
действия (rollback, scale, feature flag), escalation, ссылки на дашборды.
Дежурный должен понять за 5 минут.
</details>
