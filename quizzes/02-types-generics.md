# Квиз 02. Типы, generics, коллекции

### 1. Почему `List<Integer>` не является `List<Number>`?

<details>
<summary>Ответ</summary>

Дженерики инвариантны. Если бы присваивание было разрешено, через
`List<Number>` можно было бы добавить `Double` в список, который на самом деле
хранит `Integer`, и сломать типобезопасность. Для гибкости есть wildcards.
</details>

### 2. Расшифруйте PECS.

<details>
<summary>Ответ</summary>

Producer Extends, Consumer Super. Если параметр только отдаёт элементы —
`? extends T`; если только принимает — `? super T`. Если и читает, и пишет —
нужен точный `T`.
</details>

### 3. Что нельзя сделать из-за erasure?

<details>
<summary>Ответ</summary>

Нельзя `new T()`, `new T[]`, `instanceof List<String>`, нельзя перегрузить
метод только по generic-параметру. Generic-информация о полях/параметрах
доступна через reflection, но не через `getClass()`.
</details>

### 4. Зачем нужен bridge method?

<details>
<summary>Ответ</summary>

После стирания сигнатура интерфейсного метода может отличаться от сигнатуры
реализации. Компилятор генерирует синтетический bridge-метод, который приводит
тип и вызывает реальный метод, сохраняя полиморфизм.
</details>

### 5. Чем опасен mutable-ключ в HashMap?

<details>
<summary>Ответ</summary>

Хэш вычисляется при вставке. Если изменить поле, участвующее в hashCode,
элемент останется в старом бакете, а поиск пойдёт в новый. `get`, `contains`,
`remove` перестанут находить ключ. Ключи должны быть immutable.
</details>

### 6. Почему `equals` через `instanceof` может нарушить контракт?

<details>
<summary>Ответ</summary>

Подкласс проходит проверку `instanceof`, и если он добавляет поля или
переопределяет equals, симметрия может сломаться: `a.equals(b)` true, а
`b.equals(a)` false. Решение — `getClass()` или final-класс.
</details>

### 7. Почему `HashMap` использует степень двойки?

<details>
<summary>Ответ</summary>

Чтобы заменить деление по модулю на битовую маску: `(n - 1) & hash`. Это
быстрее. Поэтому capacity всегда степень двойки, а resize удваивает таблицу.
</details>

### 8. Что происходит в HashMap при коллизии?

<details>
<summary>Ответ</summary>

Элементы с одинаковым индексом складываются в связный список. Если список
дорастает до 8 при capacity ≥ 64, он превращается в red-black tree; при
уменьшении до 6 — обратно в список. Это защита от деградации при плохом
hashCode.
</details>

### 9. Почему ConcurrentHashMap не разрешает null?

<details>
<summary>Ответ</summary>

В конкурентной среде нельзя атомарно отличить «ключа нет» от «ключ есть, но
значение null». Кроме того, null ломает `computeIfAbsent` и другие атомарные
операции. Поэтому null запрещён и в ключах, и в значениях.
</details>

### 10. `Arrays.asList` vs `List.of`?

<details>
<summary>Ответ</summary>

`Arrays.asList` — view на массив, размер фиксирован, элементы можно менять,
null разрешён. `List.of` — неизменяемый, null запрещён, не связан с исходным
массивом.
</details>

### 11. Почему `remove(1)` из `List<Integer>` может удалить не то?

<details>
<summary>Ответ</summary>

Есть две перегрузки: `remove(int index)` и `remove(Object o)`. Литерал `1`
выбирает `remove(int)`, то есть удаление по индексу. Чтобы удалить значение,
нужно `remove(Integer.valueOf(1))`.
</details>

### 12. Когда `Optional.orElse` опасен?

<details>
<summary>Ответ</summary>

Когда fallback дорогой или имеет побочные эффекты: `orElse` вычисляется всегда,
даже при наличии значения. В таких случаях нужен `orElseGet`.
</details>

### 13. Почему `1.0 == 1.00` для BigDecimal может быть false?

<details>
<summary>Ответ</summary>

`BigDecimal.equals` учитывает scale: `1.0` и `1.00` имеют разный масштаб и
считаются разными. `compareTo` сравнивает числовое значение и вернёт 0.
Для сравнения сумм используйте `compareTo`.
</details>

### 14. Что не так с `List.of(...).contains(null)`?

<details>
<summary>Ответ</summary>

`List.of` запрещает null, и `contains(null)` бросает NPE (в некоторых
реализациях — через проверку аргумента). Не передавайте null в неизменяемые
коллекции.
</details>

### 15. Чем `subList` опасен?

<details>
<summary>Ответ</summary>

Это view на исходный список, а не копия. Изменения отражаются в родителе;
структурное изменение родителя (кроме через сам subList) приводит к
`ConcurrentModificationException`. Для независимой копии — `List.copyOf`.
</details>
