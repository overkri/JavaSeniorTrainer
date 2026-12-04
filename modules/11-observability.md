# 11. Observability: логи, метрики, трейсы

## Зачем это на собесе

Сеньор отвечает за то, чтобы систему можно было **отладить в проде**, а не
только написать. На собеседовании спрашивают:
- как найти медленный запрос;
- как связать логи разных сервисов;
- почему p99 высокий, а среднее нормальное;
- как не взорвать кардинальность метрик.

## Три столпа

| Сигнал | Отвечает на вопрос | Стоимость |
|--------|--------------------|-----------|
| Логи | что произошло | высокая (объём) |
| Метрики | как часто/насколько | низкая (агрегаты) |
| Трейсы | где время | средняя (семплирование) |

Их связывает **контекст**: trace id, span id, request id, tenant id.

## Логи

- структурированные (JSON), а не «строка с конкатенацией»;
- уровни: ERROR — действие человека, WARN — деградация, INFO — бизнес-события,
  DEBUG — диагностика (не в проде по умолчанию);
- correlation id в MDC, trace/span id — из трейсинга;
- не логируйте PII/секреты/токены/номера карт;
- sampling для высоконагруженных INFO-логов;
- log aggregation (ELK/Loki/CloudWatch), retention, стоимость.

```java
try (var ignored = MDC.putCloseable("requestId", requestId)) {
    log.info("order created orderId={}", orderId);
}
```

<details>
<summary>Почему нельзя логировать всё на INFO?</summary>

Объём и стоимость: высоконагруженный сервис генерирует терабайты, растёт
latency из-за I/O, шум мешает искать ошибки. INFO — для значимых бизнес-событий;
детали — DEBUG с sampling/включением по запросу.
</details>

## Метрики

Типы (Micrometer/Prometheus):

- **Counter** — монотонно растёт (requests, errors);
- **Gauge** — текущее значение (queue size, connections);
- **Histogram** — распределение (latency, payload size); в Prometheus —
  buckets + `_sum`/`_count`;
- **Summary** — квантили на клиенте (осторожно с агрегацией).

### p99 и среднее

Среднее скрывает хвосты. 1% запросов по 5 секунд может не влиять на average, но
испортит пользовательский опыт. Смотрите p50/p95/p99, max, error rate.

<details>
<summary>Почему нельзя усреднять p99 по инстансам?</summary>

Квантили не аддитивны: среднее p99 двух узлов не равно p99 общей выборки.
Нужны гистограммы/buckets и агрегация по ним (или percentile over time в
Prometheus с осторожностью). Summary-квантили агрегировать нельзя.
</details>

### Кардинальность

Метка `user_id`, `request_id`, `url` с параметрами — путь к cardinality
explosion: миллионы серий, память, медленные запросы. Метки должны быть
ограниченными: method, status, endpoint template, region.

<details>
<summary>Как метрика может уронить Prometheus?</summary>

Высокая кардинальность: каждая уникальная комбинация меток — отдельная серия.
`user_id`/`request_id` создают миллионы серий, растёт память и время запросов.
Ограничивайте метки, используйте exemplars/трейсы для точечной диагностики.
</details>

### RED/USE и SLO

- **RED**: Rate, Errors, Duration — для сервисов;
- **USE**: Utilization, Saturation, Errors — для ресурсов;
- **SLI**: измеримый показатель (success rate, latency);
- **SLO**: целевое значение (99.9% успешных за 30 дней);
- **error budget**: сколько можно нарушать; burn rate — скорость расходования.

<details>
<summary>Чем SLO отличается от SLA?</summary>

SLA — юридическое обязательство перед клиентом с последствиями. SLO — внутренняя
цель, более строгая, чтобы не нарушить SLA. SLI — то, что измеряем.
</details>

## Трейсы

- **trace** — цепочка операций с одним trace id;
- **span** — операция с start/end, атрибутами, parent span id;
- **W3C traceparent**: `00-<trace-id>-<span-id>-<flags>`;
- контекст передаётся через HTTP-заголовки, сообщения Kafka, gRPC metadata;
- sampling: head (решение в начале) vs tail (по результату, нужен collector);
- baggage — данные, передаваемые по цепочке (осторожно с PII).

<details>
<summary>Как пробросить trace context в пул потоков?</summary>

Как MDC: снять snapshot в потоке-отправителе, восстановить в задаче и очистить.
В OpenTelemetry для этого есть `Context.current()` + `Context.wrap(Runnable)`,
в Spring — `TaskDecorator`/`ContextPropagatingTaskDecorator`. Лаб `m11.ex1`
делает это вручную.
</details>

<details>
<summary>Почему трейс может «разорваться» на асинхронном вызове?</summary>

Контекст хранится в ThreadLocal. При переходе в другой поток/CompletableFuture/
Kafka consumer он не переезжает сам. Нужна инструментация: обёртки executor,
заголовки сообщений, реактивный context propagation.
</details>

## Инструментация

- **OpenTelemetry** — API/SDK, автоинструментация агентами, экспортёры;
- **Micrometer** — фасад метрик; **Micrometer Tracing** — мост к Brave/OTel;
- Spring Boot Actuator — health, metrics, traces;
- JDBC/HTTP/Kafka instrumentation — spans и метрики «из коробки»;
- custom spans для бизнес-операций, но не всё подряд.

<details>
<summary>Что инструментировать в первую очередь?</summary>

Входные HTTP/gRPC, исходящие HTTP/DB/Kafka, транзакции, кэш, пулы, ошибки.
Этого достаточно, чтобы найти, где время. Custom spans — для ключевых
бизнес-операций, которые не видны в инфраструктуре.
</details>

## Профайлинг в проде

- JFR/async-profiler по требованию;
- continuous profiling (Pyroscope, Datadog, Grafana) с низким overhead;
- CPU, allocation, lock, wall-clock;
- сравнение профилей до/после деплоя;
- flame graphs + трейсы + метрики вместе.

## Алерты

- алертите на **симптомы** (SLO burn, error rate, p99), а не на причины (CPU);
- пороги с окном и for, чтобы не шуметь;
- runbook на каждый алерт;
- дежурный должен понять, что делать, за 5 минут.

<details>
<summary>Почему алерт «CPU > 80%» плохой?</summary>

Высокий CPU может быть нормой при нагрузке, а проблема — в latency/errors.
Алерт на причину без контекста шумит и не говорит, что делать. Лучше алерт на
SLO burn rate + диагностические метрики в runbook.
</details>

## Лаб

`platform/.../observability/ContextPropagatingExecutor.java` — проброс MDC и
TraceContext в пул, очистка после задачи, вложенные отправки. Тест:
`ContextPropagatingExecutorTest`.

## Вопросы на собесе

1. Чем логи, метрики и трейсы отличаются и когда что использовать?
2. Как связать логи и трейсы?
3. Почему p99 важнее среднего?
4. Как не взорвать кардинальность метрик?
5. Что такое SLI/SLO/error budget?
6. Как работает W3C traceparent?
7. Чем head sampling отличается от tail?
8. Как пробросить контекст в пул/CompletableFuture?
9. Что инструментировать в первую очередь?
10. Почему алерты на CPU — плохая идея?

<details>
<summary>Ответы кратко</summary>

1. Логи — события, метрики — агрегаты, трейсы — путь запроса. Логи для
   деталей, метрики для алертов/трендов, трейсы для поиска узкого места.
2. trace/span id в MDC/структурированных логах; переход из лога в трейс.
3. Среднее скрывает хвосты; p99 показывает опыт 1% пользователей и деградацию.
4. Ограниченные метки (method/status/endpoint), без user/request id; exemplars
   и трейсы для точечной диагностики.
5. SLI — измерение, SLO — цель, error budget — допустимое нарушение; burn rate
   — скорость расхода.
6. Заголовок `00-traceId-spanId-flags`, передаётся по цепочке; sampling flags.
7. Head — решение в начале, дешевле; tail — после запроса, можно семплировать
   ошибки/медленные, но нужен collector и буферизация.
8. Snapshot контекста + обёртка задачи (capture/restore/clear) или
   Micrometer/OTel context propagation.
9. Входные HTTP, исходящие HTTP/DB/Kafka, транзакции, пулы, ошибки.
10. CPU может быть нормой; алерт на причину не говорит о пользовательском
    эффекте. Лучше SLO burn + диагностика.
</details>
