# 03. Конкурентность: основы

## Зачем это на собесе

Конкурентность — главный фильтр на сеньора. Здесь недостаточно знать
`synchronized`: нужно уметь объяснить **visibility**, **atomicity** и
**ordering**, найти deadlock по дампу и не написать «почти работающий» singleton.
Почти все вопросы сводятся к трём вещам:

1. Видит ли один поток изменения другого?
2. Может ли операция выполниться частично?
3. В каком порядке видны операции?

## Java Memory Model и happens-before

JMM определяет, какие записи гарантированно видны читателю. Основные правила
**happens-before**:

- всё, что было в потоке до `Thread.start()`, видно новому потоку;
- всё, что делает поток, видно после `Thread.join()`;
- выход из `synchronized` happens-before входом в тот же монитор;
- запись в `volatile` happens-before чтением той же переменной;
- `final`-поля безопасно опубликованы, если объект не «утёк» из конструктора;
- операции в `java.util.concurrent` задают свои happens-before;
- отношение транзитивно.

Без happens-before поток может увидеть **старое** значение или увидеть
изменения в другом порядке. Это не «баг железа», а разрешённое поведение
компилятора/CPU.

<details>
<summary>Почему `while (!stop) {}` может крутиться вечно?</summary>

Если `stop` не `volatile` и не защищён синхронизацией, JIT может вынести
чтение из цикла, и поток не увидит запись другого потока. Это классическая
проблема видимости. Решения: `volatile`, `AtomicBoolean`, синхронизация или
`Thread.interrupt()`.
</details>

## volatile

`volatile` даёт:

- **видимость**: запись сразу видна читателям;
- **ordering**: запрещает переупорядочивание вокруг доступа;
- **не даёт атомарности** составных операций.

```java
private volatile boolean running = true;

public void stop() { running = false; }

public void run() {
    while (running) {
        // ...
    }
}
```

`volatile` подходит для флагов, одноразовой публикации, DCL. Не подходит для
`count++` — это чтение, сложение и запись; нужен `AtomicInteger` или lock.

## synchronized и мониторы

- вход в `synchronized` захватывает монитор объекта/класса;
- монитор реентерабелен: поток может войти повторно;
- выход из блока happens-before входом другого потока в тот же монитор;
- `wait()` освобождает монитор и ждёт `notify/notifyAll`; используйте `while`
  вокруг `wait()` из-за spurious wakeups;
- `notify()` будит один случайный поток — часто нужен `notifyAll()`;
- `wait/notify` вызываются только под монитором, иначе `IllegalMonitorStateException`.

<details>
<summary>Чем `wait/notify` отличается от `Condition.await/signal`?</summary>

`Condition` привязан к `ReentrantLock`, позволяет несколько очередей ожидания
(например, `notEmpty` и `notFull`), поддерживает `awaitNanos`, `awaitUntil`,
честные блокировки и прерывание. `wait/notify` — один монитор и одна очередь,
проще, но грубее.
</details>

## Атомарные классы и CAS

`AtomicInteger`, `AtomicLong`, `AtomicReference` используют CAS
(compare-and-swap). CAS может «прокрутиться» при конкуренции; под высокой
нагрузкой лучше `LongAdder`/`LongAccumulator` (меньше contention).

**ABA-проблема**: значение изменилось A→B→A, CAS думает, что не менялось.
Решения: `AtomicStampedReference`, версионные поля, блокировки.

`VarHandle` (Java 9) даёт доступ к разным режимам памяти: plain, opaque,
acquire/release, volatile. На собеседовании достаточно знать, что это
низкоуровневый инструмент для библиотек, а не повседневный API.

## Блокировки

- `ReentrantLock` — явный lock, `tryLock` с таймаутом, fairness, `Condition`;
- `ReadWriteLock` — много читателей/один писатель; под нагрузкой может быть
  медленнее простого lock;
- `StampedLock` — optimistic read, не реентерабельный, требует осторожности;
- `Semaphore` — ограничение количества одновременных операций;
- `CountDownLatch` — одноразовый барьер «дождаться N событий»;
- `CyclicBarrier` — многоразовая точка встречи потоков;
- `Phaser` — более гибкий барьер.

Правило: **всегда** освобождайте lock в `finally`, иначе первый же exception
повесит систему.

## Deadlock

Четыре условия: mutual exclusion, hold-and-wait, no preemption, circular wait.
Достаточно разорвать одно. На практике:

- упорядочивайте захват блокировок (например, по id);
- используйте `tryLock(timeout)` и откатывайтесь;
- не вызывайте чужой код под lock;
- не держите lock во время I/O;
- диагностируйте по thread dump: ищите `- waiting to lock` и цикл.

<details>
<summary>Как найти deadlock в проде?</summary>

`jcmd <pid> Thread.print` или `jstack <pid>`. JVM часто печатает секцию
`Found one Java-level deadlock`. Если её нет — строим граф: поток A ждёт lock,
который держит B, и т.д. В лабе `m06.ex1` вы пишете такой анализатор.
</details>

## ThreadLocal

`ThreadLocal` хранит значение в `ThreadLocalMap` каждого потока. В пулах потоков
значение живёт до `remove()` и может утечь вместе с classloader'ом.

```java
try {
    MDC.put("requestId", requestId);
    // ...
} finally {
    MDC.clear(); // или remove конкретного ключа
}
```

`InheritableThreadLocal` копирует значение в дочерний поток при создании, но не
работает с пулами и virtual threads так, как ожидается. Для контекста запроса
лучше `ScopedValue` (Java 25) или явная передача параметра.

## Безопасная публикация и immutability

Объект безопасно опубликован, если другой поток видит его полностью
инициализированным. Способы:

- `final`-поля + отсутствие утечки `this` из конструктора;
- `volatile`-ссылка;
- `synchronized`;
- `ConcurrentHashMap`/`BlockingQueue`;
- статическая инициализация (class initialization safe).

Immutable-объект (все поля final, нет сеттеров, defensive copy) — самый простой
способ не иметь проблем с visibility.

<details>
<summary>Почему double-checked locking без volatile сломан?</summary>

Поток может увидеть ненулевую ссылку на объект, который ещё не полностью
сконструирован: запись ссылки может произойти раньше записи полей. `volatile`
запрещает такое переупорядочивание. Альтернатива — holder-idiom, который
использует гарантии инициализации класса.
</details>

## Частые баги

- `count++` без атомарности;
- check-then-act: `if (!map.containsKey(k)) map.put(k, v)` — нужен `putIfAbsent`;
- ленивая инициализация без синхронизации;
- `SimpleDateFormat` в общем поле (не потокобезопасен);
- `HashMap` под конкурентной записью (может зациклиться в старых JDK, сейчас —
  порча данных);
- `ThreadLocal` без `remove()` в пуле;
- блокировка на `String`/`Integer` (интернированные объекты — общий монитор);
- вызов `notify` вместо `notifyAll` и потеря сигнала;
- `System.out.println` под lock (медленно, может менять тайминги).

## Лабы

- `core/.../concurrency/SafeSingleton.java` — безопасная ленивая инициализация.
- `core/.../concurrency/BoundedBuffer.java` — producer-consumer на
  `ReentrantLock` + `Condition`.

Тесты: `SafeSingletonTest`, `BoundedBufferTest`.

## Вопросы на собесе

1. Что такое happens-before и зачем оно нужно?
2. `volatile` vs `synchronized`: что общего и в чём разница?
3. Почему `i++` не атомарен?
4. Как работает double-checked locking и почему нужен volatile?
5. Что такое ABA и как с ней бороться?
6. Как возникает deadlock и как его предотвратить?
7. Чем `ReentrantLock` отличается от `synchronized`?
8. Почему `ThreadLocal` течёт в пулах?
9. Как безопасно опубликовать immutable-объект?
10. Что не так с `SimpleDateFormat` в статическом поле?

<details>
<summary>Ответы кратко</summary>

1. Правило видимости/порядка между операциями разных потоков; без него чтение
   может увидеть старое значение или переупорядочивание.
2. Оба дают видимость и ordering; `synchronized` ещё mutual exclusion и
   реентерабельность. `volatile` не защищает составные операции.
3. Это read-modify-write из трёх шагов; между ними другой поток может вклиниться.
4. Проверка без lock, затем lock и повторная проверка; ссылка должна быть
   `volatile`, иначе возможна публикация частично сконструированного объекта.
5. A→B→A: CAS не замечает промежуточное изменение; нужны версии/stamp.
6. Циклическое ожидание ресурсов; упорядочить захват, использовать tryLock,
   не держать lock при I/O.
7. `ReentrantLock` даёт tryLock, fairness, несколько Condition, interruptible
   lock; требует `unlock` в finally.
8. Пул переиспользует потоки; ThreadLocalMap живёт вместе с потоком, значения
   и classloader не освобождаются без remove.
9. final-поля, отсутствие утечки this, публикация через volatile/синхронизацию/
   concurrent-коллекцию.
10. Он не потокобезопасен; используйте `DateTimeFormatter` (immutable,
    thread-safe) или отдельный экземпляр на поток.
</details>
