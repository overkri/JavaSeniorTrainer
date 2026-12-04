# Квиз 04. Конкурентность: практика

### 1. Опишите порядок приёма задач ThreadPoolExecutor.

<details>
<summary>Ответ</summary>

Если потоков меньше core — создать. Иначе — в очередь. Если очередь заполнена
и потоков меньше max — создать. Иначе — rejection. Поэтому с unbounded
очередью max никогда не достигается.
</details>

### 2. Почему `newFixedThreadPool` может привести к OOM?

<details>
<summary>Ответ</summary>

Он использует `LinkedBlockingQueue` без ограничения. При нагрузке задачи
копятся в очереди, память растёт, пул не расширяется. Нужен bounded queue и
обработка переполнения.
</details>

### 3. Как оценить размер пула для I/O-bound сервиса?

<details>
<summary>Ответ</summary>

`N * (1 + W/C)`, где N — ядра, W — время ожидания, C — время CPU. Но
ограничителем часто выступает downstream (БД, HTTP), поэтому пул не должен
превышать его лимиты. Проверяйте p99 и saturation.
</details>

### 4. Что такое Little's law?

<details>
<summary>Ответ</summary>

`L = λW`: среднее число задач в системе равно интенсивности поступления,
умноженной на среднее время пребывания. Помогает оценить конкурентность:
1000 RPS × 50 мс = 50 одновременных запросов.
</details>

### 5. `thenApply` vs `thenCompose`.

<details>
<summary>Ответ</summary>

`thenApply` — преобразование значения (map). `thenCompose` — возвращает
`CompletableFuture` и разворачивает его (flatMap), чтобы не было
`CompletableFuture<CompletableFuture<T>>`.
</details>

### 6. Почему `CompletableFuture` может вызвать thread starvation?

<details>
<summary>Ответ</summary>

Если стадии блокируются (`.join()`, I/O) внутри ограниченного пула, все потоки
могут ждать результаты задач, которые стоят в очереди этого же пула. Нужно не
блокировать, использовать отдельный пул или увеличить ёмкость.
</details>

### 7. Когда parallel stream — плохая идея?

<details>
<summary>Ответ</summary>

При блокирующем I/O, использовании общего common pool, stateful-лямбдах,
небольших коллекциях, необходимости порядка и при конкуренции с другими
задачами за common pool. Для I/O — явный executor/virtual threads.
</details>

### 8. Почему virtual threads не пулируют?

<details>
<summary>Ответ</summary>

Пул ограничивает число одновременно выполняемых задач и возвращает проблемы
голодания при блокировках. Virtual thread дешёвый; создавайте по потоку на
задачу. Для ограничения downstream — `Semaphore`.
</details>

### 9. Что происходит с транзакцией в `@Async`?

<details>
<summary>Ответ</summary>

Транзакционный контекст привязан к потоку. В новом потоке транзакции нет, если
не настроен проброс/`REQUIRES_NEW` вручную. Это частая причина «сохранилось не
то» или «изменения не откатились».
</details>

### 10. Как ограничить параллелизм virtual threads?

<details>
<summary>Ответ</summary>

`Semaphore` с `tryAcquire(timeout)` вокруг вызова downstream. Не пул и не
`maximumPoolSize`. Лимит выбирается по возможностям downstream и памяти.
</details>

### 11. Как безопасно завершить ExecutorService?

<details>
<summary>Ответ</summary>

`shutdown()`, затем `awaitTermination(timeout)`, при необходимости
`shutdownNow()`. Не забыть в `finally`. Проверить, что задачи не теряются и
прерывание корректно обрабатывается.
</details>

### 12. Чем `CallerRunsPolicy` полезен?

<details>
<summary>Ответ</summary>

Он выполняет задачу в потоке вызывающего, создавая естественный backpressure:
продюсер замедляется, очередь не растёт бесконечно. Подходит для фоновых
задач; для API лучше быстро вернуть 429/503.
</details>

### 13. Почему `forEach` в parallel stream не гарантирует порядок?

<details>
<summary>Ответ</summary>

Порядок обработки не определён; `forEach` — терминальная операция без
гарантии encounter order. `forEachOrdered` сохраняет порядок, но ограничивает
параллелизм. Для порядка лучше последовательный stream.
</details>

### 14. Как пробросить MDC в пул потоков?

<details>
<summary>Ответ</summary>

Сделать снимок `MDC.getCopyOfContextMap()` при отправке, восстановить в
обёртке задачи и очистить в `finally`. Либо использовать готовый
`TaskDecorator`/context-propagation. Лаб `m11.ex1`.
</details>

### 15. Что такое structured concurrency?

<details>
<summary>Ответ</summary>

Модель, где дочерние задачи живут в scope родителя: родитель не завершится,
пока дети не завершатся; отмена и ошибки распространяются по иерархии. В Java
25 это preview (`StructuredTaskScope`). Упрощает отмену и утечки задач.
</details>
