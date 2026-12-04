# Квиз 09. JPA/Hibernate и N+1

### 1. Что такое persistence context?

<details>
<summary>Ответ</summary>

Unit of work вокруг EntityManager: first-level кэш, набор managed-сущностей,
dirty checking. В его пределах повторный `find` по id не идёт в БД, а изменения
синхронизируются при flush/commit.
</details>

### 2. Перечислите состояния сущности.

<details>
<summary>Ответ</summary>

New/transient (не в БД), managed (в persistence context), detached (была
managed, контекст закрыт), removed (помечена на удаление).
</details>

### 3. Чем flush отличается от commit?

<details>
<summary>Ответ</summary>

Flush отправляет накопленные SQL в БД, но транзакция ещё может откатиться.
Commit делает flush и фиксирует транзакцию. Flush можно вызвать вручную.
</details>

### 4. Как возникает N+1?

<details>
<summary>Ответ</summary>

Загружаем N сущностей одним запросом, затем в цикле обращаемся к ленивой
коллекции/связи — Hibernate делает по запросу на каждую. Часто маскируется
сериализацией в JSON или OSIV.
</details>

### 5. Как найти N+1 в тесте/проде?

<details>
<summary>Ответ</summary>

Hibernate Statistics (`prepareStatementCount`), SQL-лог, p6spy/datasource-proxy,
APM/трейсы с повторяющимися запросами. В тесте — assert на количество запросов.
</details>

### 6. Четыре способа исправить N+1.

<details>
<summary>Ответ</summary>

JOIN FETCH, `@EntityGraph`, batch fetching (`default_batch_fetch_size`/
`@BatchSize`), DTO projection; дополнительно — два запроса (id + `IN`).
</details>

### 7. Почему JOIN FETCH с пагинацией опасен?

<details>
<summary>Ответ</summary>

JOIN размножает строки; Hibernate не может применить LIMIT к корневым
сущностям и делает in-memory pagination (HHH000104). Нужны два запроса или
DTO-проекция.
</details>

### 8. Что такое OSIV и чем он плох?

<details>
<summary>Ответ</summary>

Open Session in View держит EntityManager открытым до конца HTTP-запроса.
Соединение занято дольше, N+1 скрывается, сессия живёт во время сериализации,
границы транзакции размываются. Лучше DTO и явная загрузка в сервисе.
</details>

### 9. Почему `LazyInitializationException` появляется в контроллере?

<details>
<summary>Ответ</summary>

Сервис вернул detached-сущность, сессия закрыта, а контроллер/Jackson
обращается к ленивой коллекции. Нужно загрузить данные внутри транзакции и
вернуть DTO.
</details>

### 10. Почему IDENTITY мешает batch insert?

<details>
<summary>Ответ</summary>

ID выдаёт БД при INSERT, поэтому Hibernate должен выполнить каждый INSERT
отдельно, чтобы получить id. SEQUENCE позволяет получить id заранее и батчить.
</details>

### 11. Как работает optimistic locking в JPA?

<details>
<summary>Ответ</summary>

Поле `@Version`; при UPDATE Hibernate добавляет `where version = ?` и
инкрементирует версию. Если 0 строк — `OptimisticLockException`; приложение
повторяет операцию.
</details>

### 12. Когда L2-кэш опасен?

<details>
<summary>Ответ</summary>

При частых изменениях и нескольких инстансах без распределённой инвалидации:
один узел видит старые данные. Кэшируйте read-mostly справочники с понятной
стратегией инвалидации.
</details>

### 13. Почему нельзя возвращать сущность из REST-контроллера?

<details>
<summary>Ответ</summary>

Ленивые поля → N+1/LazyInitializationException, циклические ссылки, лишние
данные, связь API со схемой БД. Используйте DTO/projection.
</details>

### 14. Чем `Page` отличается от `Slice`?

<details>
<summary>Ответ</summary>

`Page` выполняет дополнительный `count(*)` для общего числа страниц; `Slice`
знает только, есть ли следующая страница. Для бесконечной прокрутки/больших
таблиц `Slice` или keyset дешевле.
</details>

### 15. Как безопасно обновлять сущность в конкурентной среде?

<details>
<summary>Ответ</summary>

Короткая транзакция, optimistic `@Version` с retry либо pessimistic lock
`PESSIMISTIC_WRITE` с таймаутом. Не держать транзакцию во время внешних
вызовов.
</details>
