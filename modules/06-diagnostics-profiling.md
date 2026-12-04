# 06. Диагностика и профайлинг

## Зачем это на собесе

Сеньор — это человек, которого зовут в 3 утра. На собеседовании проверяют не
знание флагов, а **алгоритм**: что смотреть первым, какие гипотезы проверять,
как не сделать хуже. Этот модуль — про то, как из симптома «сервис тормозит»
дойти до причины.

## Алгоритм диагностики

1. **Симптом и масштаб.** Что именно болит: latency, errors, CPU, память,
   очередь? С какого времени? Что менялось (деплой, конфиг, трафик)?
2. **Метрики.** p50/p95/p99, RPS, error rate, saturation (CPU, heap, GC,
   connections, thread pool queue), downstream latency.
3. **Логи.** Ошибки, таймауты, retries, OOM, GC pauses, медленные запросы.
4. **Трейсы.** Где именно время: сервис, БД, внешний вызов, очередь.
5. **Профиль/дамп.** CPU, allocation, lock, heap, thread dump — под конкретную
   гипотезу.
6. **Проверка.** Меняем одну переменную, смотрим на метрику, фиксируем результат.

> Не начинайте с heap dump, если проблема в CPU. И не делайте `jmap -dump` на
> проде без понимания паузы и объёма.

## Инструменты

| Инструмент | Для чего |
|------------|----------|
| `jps -lv` | список JVM-процессов |
| `jcmd <pid> VM.flags` | флаги, ergonomics |
| `jcmd <pid> Thread.print` | thread dump |
| `jcmd <pid> GC.heap_info` | heap, GC, метаданные |
| `jcmd <pid> GC.class_histogram` | гистограмма классов |
| `jcmd <pid> JFR.start/dump` | запись JFR |
| `jcmd <pid> VM.native_memory summary` | NMT |
| `jstack <pid>` | thread dump |
| `jmap -dump:live,format=b,file=heap.hprof <pid>` | heap dump |
| `jstat -gcutil <pid> 1000` | GC в реальном времени |
| `jfr print/summary` | анализ JFR |
| `asprof` (async-profiler) | CPU/alloc/lock/wall профиль |
| Eclipse MAT | анализ heap dump |

## Thread dump

Что смотреть:

- состояния `RUNNABLE`, `BLOCKED`, `WAITING`, `TIMED_WAITING`;
- `BLOCKED` на мониторе — кто держит;
- `- waiting to lock <0x...>` / `- locked <0x...>`;
- пулы: имена потоков, размер очереди;
- deadlock-секция, если JVM её нашла;
- virtual threads: `jcmd <pid> Thread.dump_to_file -format=json file=...`.

<details>
<summary>Чем `BLOCKED` отличается от `WAITING`?</summary>

`BLOCKED` — поток ждёт монитор (вход в synchronized), потому что его держит
другой поток. `WAITING` — поток ждёт уведомления/join/park без таймаута;
`TIMED_WAITING` — с таймаутом. Для deadlock важны `BLOCKED` и цепочки
`waiting to lock`.
</details>

<details>
<summary>Почему thread dump не показывает «узкое место» в CPU?</summary>

Thread dump — мгновенный снимок. Поток может быть `RUNNABLE`, но это не значит,
что он ест CPU: он может ждать I/O в native. Для CPU нужен профайлер
(семплирование), для I/O — wall-clock профиль или трейсы.
</details>

## Heap dump и MAT

Команды:

```bash
jcmd <pid> GC.heap_dump /tmp/heap.hprof
jmap -dump:live,format=b,file=heap.hprof <pid>
```

Флаги на старте:

```bash
-XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/dumps
```

В MAT смотрите:

- **dominator tree** — кто удерживает больше всего памяти;
- **retained size** — сколько освободится, если удалить объект;
- **leak suspects** — автоматические гипотезы;
- **path to GC roots** — почему объект ещё жив;
- сравнение двух дампов — что выросло.

<details>
<summary>Почему `jmap -dump:live` может быть опасен на проде?</summary>

Он провоцирует Full GC и останавливает приложение на время дампа; файл может
занять гигабайты и диск. На больших heap это минуты. Лучше снимать с
реплики/канареечного экземпляра или использовать JFR/continuous profiling.
</details>

## JFR

JFR — встроенный low-overhead профайлер и трассировщик событий.

```bash
jcmd <pid> JFR.start name=profile settings=profile duration=120s filename=/tmp/app.jfr
jcmd <pid> JFR.dump name=profile filename=/tmp/app.jfr
jfr summary /tmp/app.jfr
jfr print --events jdk.ExecutionSample,jdk.GCPhasePause /tmp/app.jfr
```

Что смотреть:

- `jdk.ExecutionSample` — CPU-профиль (стек);
- `jdk.ObjectAllocationSample` / `jdk.ObjectAllocationInNewTLAB` — аллокации;
- `jdk.GCPhasePause` — паузы GC;
- `jdk.ThreadPark`, `jdk.JavaMonitorEnter` — блокировки;
- `jdk.SocketRead/Write` — I/O;
- `jdk.VirtualThreadPinned` (21+) — pinning.

JFR можно включать на старте:

```bash
-XX:StartFlightRecording=filename=app.jfr,settings=profile,dumponexit=true
```

## async-profiler

Режимы:

```bash
asprof -d 30 -e cpu -f cpu.html <pid>
asprof -d 30 -e alloc -f alloc.html <pid>
asprof -d 30 -e lock -f lock.html <pid>
asprof -d 30 -e wall -f wall.html <pid>
```

- `cpu` — семплирование по CPU (perf_events или itimer);
- `alloc` — аллокации (TLAB);
- `lock` — конкуренция за блокировки;
- `wall` — wall-clock, включая ожидание I/O.

Flame graph читается сверху вниз: ширина — доля времени, стек — вызовы. Ищите
широкие «плато» внизу и неожиданные фреймы.

<details>
<summary>Чем async-profiler лучше `jstack` для поиска CPU-горячки?</summary>

`jstack` — один снимок, не показывает распределение времени. async-profiler
семплирует сотни раз в секунду и строит профиль с flame graph, включая
JIT-фреймы, native, allocations и locks, с низким overhead.
</details>

## GC-логи и NMT

```bash
-Xlog:gc*:file=/var/log/app/gc.log:time,uptime,level,tags
```

Смотрите:

- частоту и длительность young/mixed/full GC;
- allocation rate и promotion rate;
- live set после GC;
- humongous allocations;
- время до safepoint.

NMT:

```bash
-XX:NativeMemoryTracking=summary
jcmd <pid> VM.native_memory summary
```

Помогает понять, куда ушла native memory: metaspace, code, GC, threads,
direct buffers.

## Плейбуки инцидентов

### CPU 100%

1. `top -H -p <pid>` — какие потоки едят CPU.
2. `jcmd Thread.print` — что делают эти потоки.
3. async-profiler CPU 30s — где горячие методы.
4. Проверить GC (может быть GC-поток), бесконечные циклы, regex, сериализацию.

### Latency выросла, CPU низкий

1. Трейсы: где время — БД, HTTP, очередь, lock.
2. Thread dump: `BLOCKED`/`WAITING`, пулы, connection pool.
3. Wall-clock профиль.
4. Проверить GC-паузы, safepoint, DNS, retries, thread starvation.

### OOM

1. Тип ошибки (heap/metaspace/direct/native thread).
2. Heap dump + MAT: dominator tree, path to GC roots.
3. JFR allocation: кто аллоцирует.
4. Сравнить с предыдущим дампом.

### Потоки растут

1. `jcmd Thread.print | grep "pool-" | wc -l`.
2. Кто создаёт потоки: `Executors.newCachedThreadPool`, `@Async` без пула,
   `new Thread` в цикле, клиенты HTTP.
3. Ограничить пулы, закрывать ресурсы, проверить утечки.

### Deadlock

1. Thread dump.
2. Найти цикл `waiting to lock` → `locked`.
3. Исправить порядок захвата/таймауты.
4. Добавить мониторинг и тест.

## Лаб

`core/.../diagnostics/ThreadDumpAnalyzer.java` — по текстовому thread dump
найдите циклы ожидания мониторов. Тесты: `ThreadDumpAnalyzerTest`.

## Вопросы на собесе

1. Как найти CPU-горячку в проде?
2. Как диагностировать утечку памяти?
3. Чем thread dump помогает при deadlock?
4. Что такое JFR и чем он отличается от async-profiler?
5. Как читать flame graph?
6. Почему heap dump может быть опасен?
7. Что смотреть в GC-логах?
8. Как понять, что дело в connection pool, а не в БД?
9. Как найти, кто создаёт лишние потоки?
10. Что делать при `OutOfMemoryError: Metaspace`?

<details>
<summary>Ответы кратко</summary>

1. `top -H`, thread dump, async-profiler CPU, JFR ExecutionSample; исключить GC.
2. Тип OOM, heap dump, MAT dominator tree/path to GC roots, JFR allocation,
   сравнение дампов.
3. Показывает `BLOCKED`, `waiting to lock` и владельцев; по цепочке находится
   цикл.
4. JFR встроен, low-overhead, пишет события; async-profiler даёт более удобные
   flame graphs и alloc/lock/wall режимы, но это внешний агент.
5. Ширина — время/семплы, нижние широкие фреймы — горячие; смотреть сверху вниз,
   искать неожиданные пути.
6. Full GC/пауза, диск, объём; на проде — с реплики или осторожно.
7. Частоту/длительность пауз, allocation/promotion rate, live set, humongous,
   full GC.
8. Метрики пула (active/idle/wait), thread dump, таймауты; если пул исчерпан —
   очередь и медленные запросы, а не CPU БД.
9. Thread dump с именами, `jcmd Thread.print`, поиск `new Thread`/`newCachedThreadPool`
   в коде, JFR thread events.
10. Classloader leak, `GC.class_histogram`, `TraceClassUnloading`, heap dump;
    не просто увеличивать metaspace.
</details>
