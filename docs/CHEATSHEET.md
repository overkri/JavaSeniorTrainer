# Шпаргалка

Одна страница перед собеседованием. Если что-то не узнаёте — откройте модуль.

## Java 17–25

| Версия | Фичи |
|--------|------|
| 17 LTS | sealed, pattern instanceof, records (16), text blocks (15) |
| 21 LTS | virtual threads, record patterns, pattern switch, sequenced collections |
| 22 | FFM final, unnamed variables |
| 23 | primitive patterns preview, ZGC generational default |
| 24 | stream gatherers, class-file API, virtual threads без pinning в synchronized |
| 25 LTS | scoped values final, compact object headers, module imports, AOT cache/profiling |

## Конкурентность

| Инструмент | Когда |
|------------|-------|
| volatile | флаг/публикация, не атомарность |
| synchronized | mutual exclusion + visibility |
| ReentrantLock | tryLock, fairness, несколько Condition |
| Atomic* | CAS, счётчики без lock |
| LongAdder | высоконагруженные счётчики |
| Semaphore | лимит одновременных операций |
| CompletableFuture | композиция async, таймауты |
| Virtual threads | блокирующий I/O, не CPU, не пул |
| Structured concurrency | scope детей, отмена, preview |

## Thread pool

```
core → queue → max → reject
```

- unbounded queue = max никогда не достигается;
- CPU-bound: ~N; IO-bound: N*(1+W/C);
- Little's law: L = λW;
- всегда bounded queue + rejection;
- `shutdown` → `awaitTermination` → `shutdownNow`.

## SQL

| Тема | Суть |
|------|------|
| B-tree | порядок колонок: equality → range → order |
| covering | index-only scan, visibility map |
| EXPLAIN | node, actual time, rows vs estimate, loops, buffers |
| seq scan | не всегда плохо: большая доля строк/маленькая таблица |
| keyset | `(created_at, id) > (?, ?)` + индекс |
| N+1 | много одинаковых запросов / loops в плане |

## Изоляция

| Уровень | Non-repeatable | Phantom | Lost update | Write skew |
|---------|----------------|---------|-------------|------------|
| Read committed | да | да | да | да |
| Repeatable read (PG) | нет | нет | нет* | да |
| Serializable | нет | нет | нет | нет |

\* В PostgreSQL — serialization failure/abort, нужен retry.

## Spring propagation

| Propagation | Поведение |
|-------------|-----------|
| REQUIRED | join/create |
| REQUIRES_NEW | отдельная транзакция, второе соединение |
| NESTED | savepoint |
| SUPPORTS | join или без tx |
| NOT_SUPPORTED | приостановить |
| MANDATORY | требует tx |
| NEVER | запрещает tx |

- self-invocation не проходит через прокси;
- checked exception не откатывает без `rollbackFor`;
- `REQUIRES_NEW` может исчерпать пул;
- `UnexpectedRollbackException` — rollback-only.

## N+1

1. JOIN FETCH
2. `@EntityGraph`
3. batch size
4. DTO projection
5. два запроса

## Observability

- p50/p95/p99, не average;
- histogram, не summary для агрегации;
- не метки user_id/request_id;
- traceparent: `00-traceId-spanId-flags`;
- MDC/trace context не переезжает в пул сам;
- SLI = измерение, SLO = цель, error budget = допустимое нарушение.

## Kafka

| Семантика | Как |
|-----------|-----|
| at-most-once | commit до обработки |
| at-least-once | commit после, дубли |
| exactly-once | транзакции + идемпотентность |

- порядок только в партиции;
- ключ → партиция;
- outbox + идемпотентный consumer;
- retry backoff+jitter, DLQ, lag per partition.

## Инцидент

1. Симптом/масштаб/что менялось.
2. Метрики: p99, errors, saturation.
3. Логи/трейсы: где время.
4. Профиль/дамп под гипотезу.
5. Одна гипотеза → проверка → фиксация.
6. Постмортем: причина, detection, prevention.

## Red flags в ответах

- «Просто добавим `@Transactional`» без границ.
- «Поставим Kafka» без требований к порядку/доставке.
- «Увеличим пул» без понимания bottleneck.
- «Сделаем микросервисы» без организационной причины.
- «Индекс на всё» без записи/селективности.
- «`synchronized` решает всё» без visibility/atomicity.
