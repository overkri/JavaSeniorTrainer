# 05. JVM: память, GC, classloading, JIT

## Зачем это на собесе

Сеньору не нужно писать свой GC, но нужно уметь ответить:
- почему приложение ест 4 ГБ, хотя `-Xmx2g`;
- почему после деплоя проседает p99;
- почему `OutOfMemoryError: Metaspace`, а не heap;
- почему прогрев занимает 10 минут и что с этим делать.

Это блок, где проверяют способность читать симптомы, а не пересказывать тюнинг
флагов.

## Runtime data areas

| Область | Что хранит | Особенности |
|---------|------------|-------------|
| Heap | объекты, массивы | общий для потоков, GC |
| Stack | фреймы, локальные переменные | по потоку, `-Xss` |
| Metaspace | метаданные классов | вне heap, растёт до лимита |
| Code cache | скомпилированный JIT-код | `-XX:ReservedCodeCacheSize` |
| Direct memory | `ByteBuffer.allocateDirect`, FFM | вне heap, `-XX:MaxDirectMemorySize` |
| PC/native | регистры, нативный код | — |

`OutOfMemoryError` может быть про heap, metaspace, direct memory, native
threads или GC overhead. Это разные диагнозы и разные лечения.

## Heap и объекты

- молодое поколение: Eden + два survivor (S0/S1);
- старое поколение: долгоживущие объекты;
- TLAB — буфер аллокации на поток, уменьшает contention;
- humongous-объекты (G1) — больше половины региона;
- compressed oops — 32-битные ссылки при heap до ~32 ГБ;
- заголовок объекта: mark word + klass pointer; compact object headers (25)
  уменьшают его;
- выравнивание объектов по 8 байт.

<details>
<summary>Почему `-Xmx` и RSS не совпадают?</summary>

Heap — не единственная память: metaspace, code cache, direct buffers, stacks,
GC structures, native libraries, JNI. Плюс glibc malloc может не возвращать
память ОС. Смотрите NMT, `pmap`, `jcmd VM.native_memory`, RSS и лимиты
контейнера.
</details>

## Classloading

Фазы: loading → linking (verification, preparation, resolution) → initialization.

- родительская делегация: сначала родитель, потом свой classloader;
- `Class.forName` инициализирует класс, `loadClass` — нет;
- статические поля и блоки инициализируются при первом активном использовании;
- порядок: суперкласс → статические поля/блоки → конструктор экземпляра;
- context classloader нужен для SPI/плагинов;
- classloader leak — частая причина `Metaspace OOM` после redeploy: статическая
  ссылка/ThreadLocal/JDBC driver держит classloader.

<details>
<summary>Почему после hot redeploy в контейнере растёт Metaspace?</summary>

Старый classloader не собирается, потому что на него ссылаются статические
поля, ThreadLocal, зарегистрированные JDBC-драйверы, shutdown hooks или
MBean. Каждый redeploy создаёт новый classloader, старый остаётся. Лечение —
убрать ссылки, дерегистрировать драйверы, использовать `-XX:+TraceClassUnloading`
и heap dump.
</details>

## Garbage collection

GC ищет достижимые объекты от корней (стек, статические поля, JNI, потоки) и
освобождает остальное. Поколенческая гипотеза: большинство объектов умирают
молодыми.

### G1 (default)

- heap делится на регионы (обычно 1–32 МБ);
- young GC — stop-the-world, копирует живые объекты;
- mixed GC — собирает young + часть old с наибольшим мусором;
- remembered sets отслеживают межрегиональные ссылки;
- SATB (snapshot-at-the-beginning) для конкурентной разметки;
- цель — предсказуемая пауза `-XX:MaxGCPauseMillis` (не гарантия);
- humongous-объекты могут вызывать фрагментацию.

### ZGC

- конкурентный, очень низкие паузы (микро/миллисекунды);
- colored pointers + load barriers;
- generational ZGC (21) — по умолчанию в новых JDK;
- больше CPU и памяти накладных расходов;
- хорош для больших heap и latency-sensitive сервисов.

### Shenandoah

- конкурентный, низкие паузы, generational в 25 (experimental);
- альтернатива ZGC, доступен в OpenJDK-сборках.

### Parallel / Serial

- throughput-oriented, stop-the-world;
- Serial — для маленьких heap/CLI;
- Parallel — для batch, где важна пропускная способность.

<details>
<summary>Как выбрать GC?</summary>

Начните с G1 по умолчанию. Если p99 страдает от пауз и heap большой — ZGC
(или Shenandoah). Если batch и важна пропускная способность — Parallel. Не
тюнингуйте флаги без метрик: сначала измерьте паузы, allocation rate, live set,
CPU.
</details>

## JIT

- интерпретатор → C1 (быстрый старт) → C2 (оптимизации);
- tiered compilation включён по умолчанию;
- профили: invocation/backedge counters, типы, ветвления;
- inlining, escape analysis, scalar replacement, lock elision, dead code
  elimination;
- deoptimization при изменении предположений;
- OSR — компиляция цикла на ходу;
- code cache может заполниться (`-XX:ReservedCodeCacheSize`).

<details>
<summary>Почему микробенчмарк без прогрева врёт?</summary>

Первые итерации идут в интерпретаторе/C1, затем C2 оптимизирует под конкретные
типы и профиль. Нужен JMH: прогрев, fork, blackhole, предотвращение dead code
elimination. Руками почти всегда получается неверно.
</details>

## Safepoints и паузы

Safepoint — точка, где JVM может остановить потоки для GC, deopt, dump. Время
до safepoint (TTSP) может быть больше самой паузы, если поток долго не
достигает safepoint (долгий counted loop, native). Смотрите `-Xlog:safepoint`.

Biased locking удалён (JDK 15), finalization deprecated, Security Manager
deprecated for removal. Не стройте архитектуру на них.

## Типы OOM

| Ошибка | Причина | Что смотреть |
|--------|---------|--------------|
| `Java heap space` | утечка/мало heap | heap dump, dominator tree |
| `Metaspace` | classloader leak, много классов | `jcmd GC.class_histogram`, classloader |
| `Direct buffer memory` | NIO/Netty, FFM | `-XX:MaxDirectMemorySize`, NMT |
| `unable to create native thread` | много потоков, лимиты | `ulimit`, thread count |
| `GC overhead limit exceeded` | GC тратит >98% времени, освобождает <2% | heap dump, live set |
| `Requested array size exceeds VM limit` | огромный массив | код/данные |

## Флаги, которые стоит знать

- `-Xms`, `-Xmx` — начальный/максимальный heap;
- `-Xss` — размер стека потока;
- `-XX:MaxDirectMemorySize`;
- `-XX:MaxMetaspaceSize`;
- `-XX:+HeapDumpOnOutOfMemoryError`, `-XX:HeapDumpPath`;
- `-Xlog:gc*:file=gc.log:time,uptime,level,tags`;
- `-XX:NativeMemoryTracking=summary`;
- `-XX:+UseG1GC`, `-XX:+UseZGC`, `-XX:+UseParallelGC`;
- `-XX:MaxGCPauseMillis`;
- `-XX:ReservedCodeCacheSize`.

## Вопросы на собесе

1. Какие области памяти есть у JVM?
2. Почему RSS больше `-Xmx`?
3. Как работает classloading и родительская делегация?
4. Почему после redeploy растёт Metaspace?
5. G1 vs ZGC: когда что?
6. Что такое humongous object?
7. Как работает JIT и почему нужен прогрев?
8. Что такое safepoint и TTSP?
9. Назовите типы OOM и их причины.
10. Как найти утечку памяти?

<details>
<summary>Ответы кратко</summary>

1. Heap, stack, metaspace, code cache, direct memory, PC/native.
2. Metaspace, code cache, direct buffers, stacks, GC structures, native
   libraries; malloc может не возвращать память.
3. Loading → linking → initialization; сначала родитель, потом свой. `forName`
   инициализирует, `loadClass` — нет.
4. Старый classloader остаётся достижимым через статику/ThreadLocal/JDBC/MBean;
   каждый redeploy добавляет новый.
5. G1 — дефолт, баланс throughput/latency; ZGC — большие heap и низкие паузы,
   ценой CPU/памяти. Parallel — batch throughput.
6. Объект больше половины региона G1; может вызвать фрагментацию и дорогую
   сборку.
7. Интерпретатор → C1 → C2, профили, inlining, escape analysis, deopt. Прогрев
   нужен, чтобы C2 собрал профиль и оптимизировал.
8. Точка, где JVM может остановить потоки. TTSP — время до её достижения;
   долгие циклы/native могут задерживать.
9. Heap, metaspace, direct, native thread, GC overhead, array size.
10. Heap dump + MAT (dominator tree, retained size), JFR allocation, сравнение
    снимков, `jcmd GC.class_histogram`.
</details>
