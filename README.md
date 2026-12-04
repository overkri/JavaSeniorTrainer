# Java Senior Trainer

Тренажёр для подготовки к собеседованию **Senior Java Backend Engineer**.
Не курс «Java с нуля» и не коллекция рецептов Spring: здесь собраны темы,
на которых сеньоров и техлидов реально валят — JVM, конкурентность, транзакции,
изоляция, N+1, прокси Spring, наблюдаемость и разбор инцидентов.

Формат: **теория → квиз → код-лаб → вопросы на собесе**. В каждом модуле есть
краткая выжимка, каверзные вопросы с ответами и ссылка на упражнение с тестами.

## Что внутри

- **15 модулей** (`modules/00-start.md` … `modules/14-mock-interview.md`).
- **13 квизов** (`quizzes/01-*.md` … `quizzes/13-*.md`) — 150+ вопросов с ответами.
- **16 упражнений в 11 лабах** с JUnit-тестами:
  - `core` — pattern matching, generics/equals, конкурентность, CompletableFuture,
    разбор thread dump;
  - `data` — keyset-пагинация, аномалии изоляции, блокировки/savepoint, N+1 в JPA;
  - `springlab` — propagation `@Transactional`, self-invocation, rollback rules;
  - `platform` — проброс MDC/trace-контекста, single-flight cache, token bucket.
- **Reference solutions** в `solutions/` и скрипт проверки
  `scripts/verify-solutions.ps1`.

## Требования

- **JDK 25** (Gradle toolchain 25; на JDK 21 часть примеров не соберётся).
- **Docker Desktop** — для `data` и `springlab` (Testcontainers поднимает
  PostgreSQL 17).
- Windows PowerShell или bash. Gradle wrapper уже в репозитории.

## Быстрый старт

```powershell
# Компиляция заглушек: должно быть зелёным
.\gradlew.bat build -x test

# Тесты конкретного модуля
.\gradlew.bat :core:test
.\gradlew.bat :data:test
.\gradlew.bat :springlab:test
.\gradlew.bat :platform:test

# Проверка reference solutions (подменяет src/main/java, прогоняет тесты, возвращает заглушки)
.\scripts\verify-solutions.ps1 -Module core
.\scripts\verify-solutions.ps1 -Module all
```

> Тесты на заглушках **падают** — это ожидаемо. Тело упражнений бросает
> `UnsupportedOperationException("TODO ...")`. Ваша задача — довести модуль до
> зелёного. Reference solutions нужны, чтобы сверить подход, а не чтобы
> подсмотреть до попытки.

## Программа

| № | Модуль | Темы | Лаб |
|---|--------|------|-----|
| 00 | [Старт и карта собеса](modules/00-start.md) | компетенции, план, формат | — |
| 01 | [Java 17–25 для сеньора](modules/01-java-17-25.md) | records, sealed, patterns, virtual threads, scoped values, FFM | `m01.ex1` |
| 02 | [Типы, generics, коллекции](modules/02-types-generics.md) | erasure, PECS, equals/hashCode, HashMap, Optional | `m02.ex1`, `m02.ex2` |
| 03 | [Конкурентность: основы](modules/03-concurrency-basics.md) | JMM, volatile, locks, deadlock, ThreadLocal | `m03.ex1`, `m03.ex2` |
| 04 | [Конкурентность: практика](modules/04-concurrency-practice.md) | пулы, CompletableFuture, virtual threads, structured concurrency | `m04.ex1` |
| 05 | [JVM: память, GC, JIT](modules/05-jvm-internals.md) | heap, metaspace, G1/ZGC, classloading, JIT, OOM | — |
| 06 | [Диагностика и профайлинг](modules/06-diagnostics-profiling.md) | jcmd, JFR, thread/heap dump, async-profiler | `m06.ex1` |
| 07 | [SQL и индексы](modules/07-sql-indexes.md) | B-tree, EXPLAIN, composite/covering, keyset | `m07.ex1` |
| 08 | [Транзакции и изоляция](modules/08-transactions-isolation.md) | MVCC, аномалии, locks, savepoint, deadlock | `m08.ex1`, `m08.ex2` |
| 09 | [JPA/Hibernate и N+1](modules/09-jpa-hibernate.md) | persistence context, fetch, N+1, batching | `m09.ex1` |
| 10 | [Spring internals и @Transactional](modules/10-spring-transactions.md) | прокси, propagation, rollback, scopes | `m10.ex1`, `m10.ex2` |
| 11 | [Observability](modules/11-observability.md) | logs/MDC, metrics, tracing, SLO | `m11.ex1` |
| 12 | [Kafka, кэш, устойчивость](modules/12-kafka-cache-resilience.md) | at-least-once, outbox, stampede, breaker | `m12.ex1`, `m12.ex2` |
| 13 | [System design и инциденты](modules/13-system-design-incidents.md) | CAP, шардирование, 10 разборов аварий | — |
| 14 | [Mock interview](modules/14-mock-interview.md) | 60+ вопросов, рубрика, план | — |

## Как проходить

1. Прочитайте модуль и ответьте на вопросы квиза **до** раскрытия `<details>`.
2. Откройте лаб, запустите тесты, добейтесь зелёного.
3. Вернитесь к разделу «Вопросы на собесе» и проговорите ответы вслух.
4. Отметьте прогресс в [PROGRESS.md](PROGRESS.md).
5. Раз в неделю устраивайте mock-интервью по модулю 14 — без подсказок.

## Структура

```text
core/        язык, типы, конкурентность, CompletableFuture, thread dump
data/        JDBC/PostgreSQL: SQL, изоляция, блокировки, JPA N+1
springlab/   Spring: propagation, self-invocation, rollback rules
platform/    MDC/trace propagation, single-flight, rate limiter
modules/     теория по модулям 00–14
quizzes/     вопросы с ответами
solutions/   reference solutions (не подключены к сборке)
scripts/     verify-solutions.ps1
```

## Что не входит

- Java с нуля, синтаксис, ООП для джунов.
- Подготовка к алгоритмическим секциям (LeetCode) — только отдельные задачи.
- Полный курс Kubernetes/DevOps — только то, что спрашивают у бэкендера.

## Лицензия

MIT. Используйте как угодно, но не выдавайте reference solutions за свои на
собеседовании :)
