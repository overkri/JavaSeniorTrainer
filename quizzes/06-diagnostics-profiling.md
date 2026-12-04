# Квиз 06. Диагностика и профайлинг

### 1. С чего начать разбор инцидента «сервис тормозит»?

<details>
<summary>Ответ</summary>

С симптома и масштаба: какие метрики (p99, errors, RPS, saturation), когда
началось, что менялось. Затем логи, трейсы, и только потом профиль/дамп под
конкретную гипотезу. Не начинать с heap dump.
</details>

### 2. Как найти поток, который ест CPU?

<details>
<summary>Ответ</summary>

`top -H -p <pid>` показывает потоки; их id переводятся в nid, затем ищем в
thread dump. Дальше async-profiler CPU или JFR ExecutionSample покажет стек.
</details>

### 3. Чем `BLOCKED` отличается от `WAITING`?

<details>
<summary>Ответ</summary>

`BLOCKED` — ждёт монитор (synchronized), `WAITING` — ждёт notify/join/park без
таймаута, `TIMED_WAITING` — с таймаутом. Для deadlock важны `BLOCKED` и
`waiting to lock`.
</details>

### 4. Как найти deadlock по thread dump?

<details>
<summary>Ответ</summary>

Ищем строки `- waiting to lock <id>` и `- locked <id>`, строим граф «поток →
владелец lock». Цикл в графе — deadlock. JVM часто печатает готовую секцию
`Found one Java-level deadlock`.
</details>

### 5. Что такое JFR и какие события смотреть?

<details>
<summary>Ответ</summary>

Java Flight Recorder — встроенный low-overhead профайлер/трассировщик.
Смотреть `jdk.ExecutionSample` (CPU), `jdk.ObjectAllocationSample`
(аллокации), `jdk.GCPhasePause` (GC), `jdk.JavaMonitorEnter`/`ThreadPark`
(блокировки), `jdk.SocketRead/Write` (I/O), `jdk.VirtualThreadPinned`.
</details>

### 6. Чем async-profiler отличается от JFR?

<details>
<summary>Ответ</summary>

Оба семплируют. async-profiler даёт удобные flame graphs и режимы cpu/alloc/
lock/wall, часто точнее по native и аллокациям; JFR встроен, всегда доступен,
пишет структурированные события и хорошо подходит для continuous recording.
</details>

### 7. Как читать flame graph?

<details>
<summary>Ответ</summary>

Ширина фрейма — доля семплов/времени, стек — вызовы. Смотрите сверху вниз:
широкие нижние фреймы — горячие методы; ищите неожиданные пути и «плато».
Инвертированный graph показывает, кто вызывает горячий метод.
</details>

### 8. Почему `jmap -dump:live` опасен?

<details>
<summary>Ответ</summary>

Он делает Full GC и остановку на время дампа; файл может быть огромным,
занять диск и нагрузить I/O. На больших heap — минуты. Снимать с реплики или
использовать JFR/continuous profiling.
</details>

### 9. Что смотреть в GC-логах?

<details>
<summary>Ответ</summary>

Частоту и длительность пауз, young/mixed/full, allocation rate, promotion rate,
live set после GC, humongous, время до safepoint. Полный GC и рост live set —
признаки утечки/нехватки heap.
</details>

### 10. Как понять, что узкое место — connection pool?

<details>
<summary>Ответ</summary>

Метрики пула: active, idle, waiters, timeout; thread dump показывает потоки,
ждущие соединение; трейсы — время в acquire. Если пул исчерпан, запросы стоят
в очереди, хотя БД может быть свободна.
</details>

### 11. Как найти утечку памяти?

<details>
<summary>Ответ</summary>

Снять heap dump (лучше два с интервалом), в MAT посмотреть dominator tree,
retained size и path to GC roots. JFR allocation покажет, кто аллоцирует.
Сравнить гистограммы классов.
</details>

### 12. Что такое NMT?

<details>
<summary>Ответ</summary>

Native Memory Tracking — учёт native-памяти JVM: metaspace, code, GC, threads,
direct buffers. Включается `-XX:NativeMemoryTracking=summary`, смотрится
`jcmd VM.native_memory summary`.
</details>

### 13. Как диагностировать `OutOfMemoryError: Metaspace`?

<details>
<summary>Ответ</summary>

Проверить рост classloader'ов/классов, `jcmd GC.class_histogram`,
`-XX:+TraceClassUnloading`, heap dump. Частая причина — redeploy без выгрузки
старого classloader.
</details>

### 14. Почему thread dump не показывает CPU-профиль?

<details>
<summary>Ответ</summary>

Это мгновенный снимок состояний, а не распределение времени. `RUNNABLE` не
значит «ест CPU»: поток может быть в native I/O. Для CPU нужно семплирование
(JFR/async-profiler), для ожиданий — wall-clock профиль.
</details>

### 15. Что делать при `unable to create native thread`?

<details>
<summary>Ответ</summary>

Проверить лимиты ОС/контейнера (ulimit, pids), число потоков, `-Xss`, утечки
потоков (cached pool, new Thread в цикле). Уменьшить число потоков или
использовать virtual threads.
</details>
