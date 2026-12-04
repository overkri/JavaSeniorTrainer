# Квиз 05. JVM

### 1. Где хранятся объекты, метаданные классов и скомпилированный код?

<details>
<summary>Ответ</summary>

Объекты — в heap; метаданные классов — в metaspace; скомпилированный JIT-код —
в code cache; локальные переменные/фреймы — в stack; direct buffers — вне heap
в native memory.
</details>

### 2. Почему RSS процесса больше `-Xmx`?

<details>
<summary>Ответ</summary>

Кроме heap: metaspace, code cache, direct memory, стеки потоков, GC-структуры,
JNI/native библиотеки. Плюс аллокатор может не возвращать освобождённую память
ОС. Смотрите NMT и `pmap`.
</details>

### 3. Что такое родительская делегация?

<details>
<summary>Ответ</summary>

Classloader сначала просит загрузить класс родителя, и только если не нашёл —
грузит сам. Это защищает core-классы от подмены и обеспечивает консистентность.
Плагины иногда нарушают её намеренно.
</details>

### 4. Чем `Class.forName` отличается от `ClassLoader.loadClass`?

<details>
<summary>Ответ</summary>

`Class.forName` по умолчанию инициализирует класс (выполняет static init).
`loadClass` только загружает/линкует, без инициализации. Есть перегрузка
`forName(..., initialize=false)`.
</details>

### 5. Почему Metaspace может течь после redeploy?

<details>
<summary>Ответ</summary>

Classloader старого приложения остаётся достижимым через статические ссылки,
ThreadLocal, JDBC-драйверы, MBean, shutdown hooks. Классы не выгружаются, и
metaspace растёт с каждым redeploy.
</details>

### 6. Чем G1 отличается от ZGC?

<details>
<summary>Ответ</summary>

G1 — региональный, generational, stop-the-world young/mixed collections, баланс
throughput и пауз. ZGC — конкурентный, очень низкие паузы, colored pointers и
load barriers, больше CPU/памяти. G1 — дефолт; ZGC — для больших heap и
latency-sensitive.
</details>

### 7. Что такое humongous object в G1?

<details>
<summary>Ответ</summary>

Объект размером больше половины региона G1. Он размещается в humongous-регионах,
может вызывать фрагментацию и дорогие сборки. Большие массивы/буферы — типичный
источник.
</details>

### 8. Зачем нужен прогрев JVM?

<details>
<summary>Ответ</summary>

Пока методы в интерпретаторе/C1, они медленнее. C2 собирает профиль и
оптимизирует: inlining, escape analysis, девиртуализация. Прогрев позволяет
достичь пиковой производительности; для API это влияет на первые минуты после
деплоя.
</details>

### 9. Что такое safepoint и TTSP?

<details>
<summary>Ответ</summary>

Safepoint — точка, где JVM может остановить все потоки для GC/deopt/dump.
TTSP (time to safepoint) — время, за которое все потоки до неё дошли. Долгие
counted loops или native-вызовы могут задерживать TTSP.
</details>

### 10. `OutOfMemoryError: Metaspace` — что делать?

<details>
<summary>Ответ</summary>

Проверить рост числа классов/classloader'ов, найти утечку classloader,
посмотреть `jcmd GC.class_histogram`, heap dump, `-XX:+TraceClassUnloading`.
Не просто увеличивать `MaxMetaspaceSize`.
</details>

### 11. `OutOfMemoryError: Direct buffer memory` — причина?

<details>
<summary>Ответ</summary>

Исчерпан лимит direct memory (`-XX:MaxDirectMemorySize` или default), обычно
из-за NIO/Netty/FFM и отсутствия освобождения буферов. Смотрите NMT и код
работы с `ByteBuffer`.
</details>

### 12. Почему `unable to create native thread` не лечится `-Xmx`?

<details>
<summary>Ответ</summary>

Это не heap, а лимит OS/контейнера на потоки (ulimit, cgroup pids) или память
под стеки. Нужно уменьшить число потоков, `-Xss`, проверить лимиты.
</details>

### 13. Как работает escape analysis?

<details>
<summary>Ответ</summary>

JIT определяет, «убегает» ли объект из метода/потока. Если нет — может
разместить поля на стеке/в регистрах (scalar replacement), убрать аллокацию,
элиминировать lock. Это одна из причин, почему микробенчмарки врут.
</details>

### 14. Что случилось с biased locking?

<details>
<summary>Ответ</summary>

Удалён в JDK 15. Он давал выигрыш для однопоточных synchronized-блоков, но
усложнял JVM и плохо работал с современными нагрузками. Не рассчитывайте на
него.
</details>

### 15. Как выбрать между G1 и Parallel?

<details>
<summary>Ответ</summary>

G1 — для сервисов с требованиями к паузам и предсказуемости. Parallel — для
batch/ETL, где важна суммарная пропускная способность, а длинная пауза
допустима. Решение — по метрикам, не по вкусу.
</details>
