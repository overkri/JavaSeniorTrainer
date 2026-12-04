# 04. Конкурентность: практика

## Зачем это на собесе

На сеньорской секции почти всегда есть задача «у нас 1000 RPS и 50 мс latency,
сколько потоков в пуле?» или «почему сервис завис, хотя CPU свободен?».
Ответ требует не знания API, а понимания очередей, backpressure и времени
ожидания.

## ThreadPoolExecutor: как он принимает задачи

Параметры:

- `corePoolSize` — сколько потоков держать постоянно;
- `maximumPoolSize` — верхняя граница;
- `keepAliveTime` — сколько жить сверх core;
- `workQueue` — очередь задач;
- `threadFactory` — имена, daemon, приоритет;
- `RejectedExecutionHandler` — что делать при переполнении.

Порядок приёма задачи:

1. если потоков меньше `corePoolSize` — создаём новый;
2. иначе кладём в очередь;
3. если очередь заполнена и потоков меньше `maximumPoolSize` — создаём новый;
4. иначе — rejection.

> Важно: `maximumPoolSize` не работает, пока очередь бесконечная. С
> `LinkedBlockingQueue` без capacity пул никогда не вырастет выше core, а
> очередь будет расти до OOM. Это классический продовый инцидент.

<details>
<summary>Почему `Executors.newFixedThreadPool` опасен?</summary>

Он использует `LinkedBlockingQueue` без ограничения. При всплеске нагрузки
задачи копятся в очереди, latency растёт, память заканчивается, а пул не
расширяется. В проде нужен явный `ThreadPoolExecutor` с bounded queue и
rejection policy.
</details>

## Размер пула

- CPU-bound: примерно `N` (или `N + 1`), где N — число ядер;
- I/O-bound: `N * (1 + W/C)`, где W — время ожидания, C — время вычислений;
- учитывайте память, соединения с БД, лимиты downstream, а не только CPU.

Little's law: `L = λ * W` — среднее число задач в системе равно интенсивности
потока, умноженной на среднее время пребывания.

Пример: 1000 RPS, 50 мс на запрос → в среднем 50 запросов одновременно. Если
каждый держит поток 50 мс, нужно около 50 потоков, но с запасом на хвосты и
блокировки — больше. Если downstream выдерживает только 20 соединений, пул
больше 20 не поможет, а навредит.

<details>
<summary>Что выбрать: больше потоков или больше экземпляров сервиса?</summary>

Зависит от bottleneck. Если потоков много, а downstream/БД не тянет — масштабирование
потоками только увеличит очередь и ошибки. Если сервис CPU-bound — горизонтальное
масштабирование. Если I/O-bound и downstream готов — virtual threads или
увеличение пула. Всегда смотрите на p99 и saturation, а не на среднее.
</details>

## Очереди и rejection

- `ArrayBlockingQueue` — bounded, честная/нечестная;
- `LinkedBlockingQueue` — может быть bounded, по умолчанию почти unbounded;
- `SynchronousQueue` — без буфера, задача сразу передаётся потоку;
- `PriorityBlockingQueue` — приоритеты, unbounded;
- `DelayQueue` — отложенные задачи.

Политики:

- `AbortPolicy` — `RejectedExecutionException` (по умолчанию);
- `CallerRunsPolicy` — выполняет задачу в потоке вызывающего (backpressure);
- `DiscardPolicy` — молча теряет;
- `DiscardOldestPolicy` — выкидывает старую задачу.

Для API лучше быстро вернуть 429/503, чем копить очередь. Для фоновых задач
можно `CallerRuns` или DLQ.

## ExecutorService: жизненный цикл

```java
ExecutorService pool = new ThreadPoolExecutor(
    8, 32, 60, TimeUnit.SECONDS,
    new ArrayBlockingQueue<>(1000),
    new ThreadFactory() { ... },
    new ThreadPoolExecutor.AbortPolicy());

try {
    // ...
} finally {
    pool.shutdown();
    if (!pool.awaitTermination(30, TimeUnit.SECONDS)) {
        pool.shutdownNow();
    }
}
```

- `shutdown()` — не принимает новые задачи, завершает текущие;
- `shutdownNow()` — прерывает потоки и возвращает очередь;
- `awaitTermination` — дождаться;
- `ThreadFactory` с именами сильно упрощает thread dump;
- uncaught exception handler не должен молча глотать ошибки.

## CompletableFuture

```java
CompletableFuture<Profile> profile = userLoader.load(id)
    .thenCombineAsync(ordersLoader.load(id), Profile::new, executor)
    .orTimeout(500, TimeUnit.MILLISECONDS)
    .exceptionally(ex -> Profile.empty(id));
```

Ключевые различия:

- `thenApply` — преобразование значения;
- `thenCompose` — цепочка асинхронных вызовов (flatMap);
- `thenCombine` — два независимых future;
- `allOf` — дождаться всех; `anyOf` — первого;
- `exceptionally` — восстановление; `handle` — и успех, и ошибка;
- `whenComplete` — побочный эффект, не меняет результат;
- `orTimeout`/`completeOnTimeout` — таймауты (Java 9+);
- `join` не бросает checked, `get` бросает.

Ловушки:

- `thenApply` без `Async` выполняется в потоке, завершившем future; это может
  быть common pool или I/O-поток;
- блокирующий вызов внутри стадии может исчерпать пул;
- `allOf` не возвращает значения — собирайте вручную;
- исключение без `exceptionally/handle` теряется, если future никто не читает;
- общий `ForkJoinPool.commonPool()` легко забить блокировками;
- `CompletableFuture` не отменяет уже выполняющуюся задачу автоматически.

<details>
<summary>Почему цепочка CompletableFuture может зависнуть на пуле из 2 потоков?</summary>

Если две задачи ждут результаты друг друга внутри того же ограниченного пула,
свободных потоков не остаётся — thread starvation. Решения: не блокировать
внутри стадий, использовать отдельный пул для блокирующих операций, увеличить
пул или перепроектировать цепочку.
</details>

## Parallel streams

- используют общий `ForkJoinPool.commonPool()`, который делится со всем
  приложением;
- плохо подходят для блокирующих операций (I/O, JDBC, HTTP);
- `forEach` не гарантирует порядок, `forEachOrdered` — гарантирует, но медленно;
- stateful-лямбды и общие изменяемые коллекции ломают корректность;
- для маленьких коллекций overhead больше выигрыша;
- кастомный пул возможен, но это хак и его надо осознанно защищать.

Правило: parallel stream — для CPU-bound вычислений над большими массивами, где
нет I/O и общих изменяемых структур. В остальных случаях — обычный stream или
явный executor.

## Virtual threads в практике

- `Executors.newVirtualThreadPerTaskExecutor()` — по потоку на задачу;
- не пулировать, не ограничивать `maximumPoolSize`;
- для лимита downstream — `Semaphore` с `tryAcquire(timeout)`;
- `ThreadLocal` дорог при миллионах потоков; `ScopedValue` лучше для контекста;
- в 21 `synchronized` мог пинить; в 24+ — уже нет (JEP 491);
- native/FFM вызовы всё ещё могут пинить;
- structured concurrency (preview) упрощает отмену и распространение ошибок.

<details>
<summary>Сколько virtual threads можно создать?</summary>

Столько, сколько задач, но не «бесконечно»: каждая занимает память под stack
(несколько КБ) и объекты. Ограничитель — память и downstream, а не OS-потоки.
Для 100k одновременных запросов это нормально, для 10 млн — нет.
</details>

## Асинхронность и бизнес-операции

- **Транзакция не переживает границу потока автоматически.** `@Transactional`
  привязан к потоку; внутри `CompletableFuture`/`@Async` он не действует, если
  не пробросить контекст.
- **MDC/trace context** не переезжает в пул сам — нужна обёртка (модуль 11).
- **Идемпотентность**: повторный вызов после таймаута не должен списывать
  деньги дважды.
- **Таймауты**: на каждый внешний вызов, с запасом меньше общего SLA.
- **Retry**: только для идемпотентных операций, с backoff и jitter, с лимитом.
- **Fire-and-forget** без обработки ошибок — способ потерять данные.

## Лаб

`core/.../async/ProfileAggregator.java` — параллельная агрегация двух
источников, fallback для необязательного, таймаут, свой executor. Тесты:
`ProfileAggregatorTest`.

## Вопросы на собесе

1. Как ThreadPoolExecutor принимает задачи? Когда срабатывает rejection?
2. Почему unbounded queue — проблема?
3. Как посчитать размер пула для 1000 RPS и 50 мс latency?
4. Чем `thenApply` отличается от `thenCompose`?
5. Почему CompletableFuture может завести пул в deadlock?
6. Когда parallel stream — плохая идея?
7. Почему virtual threads не пулируют?
8. Как ограничить параллелизм virtual threads?
9. Что происходит с `@Transactional` внутри `@Async`?
10. Как не потерять MDC в пуле потоков?

<details>
<summary>Ответы кратко</summary>

1. Core → queue → max → reject. С `maximumPoolSize` не растёт, пока очередь не
   заполнена; с unbounded очередью — никогда.
2. Задачи копятся, latency растёт, память заканчивается, пул не расширяется.
   Нужен bounded queue и явная политика отказа.
3. Little's law: 1000 * 0.05 = 50 одновременно. Дальше корректируем на I/O,
   p99, downstream-лимиты и запас.
4. `thenApply` — map значения; `thenCompose` — flatMap в другой future.
5. Блокирующие стадии занимают все потоки ограниченного пула, и задачи,
   которые должны их разбудить, не могут выполниться.
6. Блокирующий I/O, общий common pool, stateful-лямбды, маленькие коллекции,
   необходимость порядка.
7. Поток на задачу дешевле пула; пул ограничивает параллелизм и возвращает
   starvation. Для лимита — Semaphore.
8. `Semaphore` с таймаутом; не размер пула.
9. Транзакция привязана к потоку; в новом потоке её нет, если не настроен
   propagation. Операция может выполниться без транзакции или с другой.
10. Обернуть Executor и пробросить MDC/trace snapshot (capture → restore →
    clear), либо использовать Micrometer/OpenTelemetry context propagation.
</details>
