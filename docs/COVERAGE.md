# Матрица покрытия

| Модуль | Теория | Квиз | Лаб | Тесты |
|--------|--------|------|-----|-------|
| 00 Старт | `modules/00-start.md` | — | — | — |
| 01 Java 17–25 | `modules/01-java-17-25.md` | `quizzes/01-*.md` | `core/.../lang/ExprEvaluator` | `ExprEvaluatorTest` |
| 02 Типы | `modules/02-types-generics.md` | `quizzes/02-*.md` | `EmailAddress`, `Stack` | `EmailAddressTest`, `StackTest` |
| 03 Concurrency | `modules/03-concurrency-basics.md` | `quizzes/03-*.md` | `SafeSingleton`, `BoundedBuffer` | `SafeSingletonTest`, `BoundedBufferTest` |
| 04 Concurrency practice | `modules/04-concurrency-practice.md` | `quizzes/04-*.md` | `ProfileAggregator` | `ProfileAggregatorTest` |
| 05 JVM | `modules/05-jvm-internals.md` | `quizzes/05-*.md` | — | — |
| 06 Diagnostics | `modules/06-diagnostics-profiling.md` | `quizzes/06-*.md` | `ThreadDumpAnalyzer` | `ThreadDumpAnalyzerTest` |
| 07 SQL | `modules/07-sql-indexes.md` | `quizzes/07-*.md` | `OrderQueryDao` | `OrderQueryDaoTest` |
| 08 Transactions | `modules/08-transactions-isolation.md` | `quizzes/08-*.md` | `IsolationLab`, `LockingLab` | `IsolationLabTest`, `LockingLabTest` |
| 09 JPA | `modules/09-jpa-hibernate.md` | `quizzes/09-*.md` | `CustomerQueryService` | `CustomerNPlusOneTest` |
| 10 Spring | `modules/10-spring-transactions.md` | `quizzes/10-*.md` | `OuterService`, `CheckedExceptionService` | `TransactionPropagationTest` |
| 11 Observability | `modules/11-observability.md` | `quizzes/11-*.md` | `ContextPropagatingExecutor` | `ContextPropagatingExecutorTest` |
| 12 Kafka/cache | `modules/12-kafka-cache-resilience.md` | `quizzes/12-*.md` | `SingleFlightCache`, `TokenBucket` | `SingleFlightCacheTest`, `TokenBucketTest` |
| 13 System design | `modules/13-system-design-incidents.md` | `quizzes/13-*.md` | — | — |
| 14 Mock | `modules/14-mock-interview.md` | — | — | — |

## Ключевые темы по модулям

### 01
records, sealed, pattern matching, record patterns, virtual threads, pinning,
scoped values, FFM, stream gatherers, AOT cache.

### 02
generics/erasure/PECS, equals/hashCode, autoboxing, HashMap,
ConcurrentHashMap, Optional, immutable keys.

### 03
JMM/happens-before, volatile, synchronized, atomics/CAS/ABA, locks, deadlock,
ThreadLocal, safe publication.

### 04
ThreadPoolExecutor, sizing/Little's law, rejection, CompletableFuture,
parallel streams, virtual threads, structured concurrency, context propagation.

### 05
runtime areas, classloading, G1/ZGC/Shenandoah, JIT, safepoints, OOM types,
memory leaks.

### 06
jcmd/jstack/jmap/jfr, thread dump, heap dump/MAT, async-profiler, flame graphs,
GC logs, NMT, incident playbooks.

### 07
B-tree, composite/covering/partial indexes, EXPLAIN, joins, keyset pagination,
N+1 at SQL level, count/exists.

### 08
ACID, anomalies, isolation levels, MVCC/VACUUM, locks, deadlocks, savepoints,
propagation mapping, optimistic/pessimistic, idempotency, outbox/saga/2PC.

### 09
persistence context, dirty checking, N+1, fetch strategies, OSIV, equals/hashCode,
ID generation/batching, caching, locking, Spring Data.

### 10
IoC/lifecycle, scopes, circular dependencies, AOP proxies, self-invocation,
@Transactional propagation/rollback/isolation, @Async, events, Boot internals.

### 11
logs/MDC, metrics types, cardinality, p99, SLI/SLO, tracing/traceparent,
sampling, instrumentation, profiling, alerting.

### 12
Kafka partitions/offsets/groups, delivery semantics, outbox/CDC, retry/DLQ,
cache patterns/stampede/penetration/avalanche, Redis, circuit breaker, bulkhead,
backpressure.

### 13
system design framework, capacity estimation, CAP/PACELC, replication/sharding,
10 incident playbooks, STAR.

### 14
60+ rapid-fire questions, live coding, system design prompts, rubric, 4-week plan.
