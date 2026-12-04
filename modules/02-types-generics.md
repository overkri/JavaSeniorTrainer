# 02. Типы, generics и коллекции: каверзы

## Зачем это на собесе

Это любимый блок «на внимательность»: код выглядит невинно, но ведёт себя
странно. Сеньор должен не просто знать ответ, а объяснить, **где в проде это
выстрелит**. Ниже — ловушки, которые встречаются в реальном коде и на
собеседованиях.

## Generics: что нужно понимать

### Инвариантность и PECS

```java
List<Integer> ints = List.of(1, 2, 3);
List<Number> numbers = ints; // не компилируется
```

Дженерики инвариантны: `List<Integer>` не является `List<Number>`, иначе можно
было бы положить `Double` в список целых. Wildcards возвращают гибкость:

- `? extends T` — **producer**, только читаем;
- `? super T` — **consumer**, только пишем;
- PECS: **P**roducer **E**xtends, **C**onsumer **S**uper.

```java
void pushAll(Iterable<? extends E> src);
void popAll(Collection<? super E> dst);
```

<details>
<summary>Почему в `Collections.copy(List<? super T> dest, List<? extends T> src)` именно такие wildcards?</summary>

`src` только читается — можно `? extends T`, чтобы принимались списки подтипов.
`dest` только пишется — можно `? super T`, чтобы принимались списки супертипов.
Если поставить `<T>` везде, вызовы станут менее гибкими, хотя безопасность та же.
</details>

### Стирание типов

Во время выполнения `List<String>` и `List<Integer>` — один и тот же класс.
Отсюда:

- нельзя `new T()`, `new T[]`, `instanceof List<String>`;
- нельзя перегрузить методы, отличающиеся только generic-параметром;
- generic-информация доступна через `TypeToken`/`ParameterizedType`, но не
  через обычный `getClass()`;
- компилятор вставляет **bridge methods** для ковариантных возвращаемых типов.

<details>
<summary>Что такое bridge method?</summary>

Синтетический метод, который компилятор добавляет в подкласс, чтобы сохранить
полиморфизм после стирания. Например, `class StringBox implements Box<String>`
получает `Object get()` (из `Box`) и `String get()`; bridge вызывает второй.
В stack trace вы можете увидеть синтетический frame — это нормально.
</details>

### Heap pollution и `@SafeVarargs`

```java
static <T> List<T> dangerous(T... values) {
    return Arrays.asList(values); // на самом деле Object[]
}
```

Generic-массив нельзя создать безопасно; varargs с generic-типом даёт
предупреждение. `@SafeVarargs` — обещание, что метод не пишет в массив и не
возвращает его наружу. Ставьте только если действительно безопасно.

## equals/hashCode/compareTo

Контракт `equals`:

- рефлексивность, симметричность, транзитивность, согласованность;
- `x.equals(null)` — `false`;
- `equals` и `hashCode` согласованы: равные объекты имеют равные хэши.

```java
@Override
public boolean equals(Object other) {
    if (this == other) return true;
    return other instanceof EmailAddress that && value.equals(that.value);
}

@Override
public int hashCode() {
    return value.hashCode();
}
```

Ловушки:

- **наследование ломает симметричность**: `Point.equals(ColorPoint)` и наоборот;
  используйте `getClass()` или делайте класс final;
- **mutable-поля в ключах HashMap**: изменили поле — ключ «потерялся»;
- `BigDecimal.equals` учитывает scale (`1.0` != `1.00`), `compareTo` — нет;
- `double`/`float` NaN: `NaN != NaN`, но `Double.equals` считает NaN равными;
- record генерирует корректные `equals/hashCode`, но не `Comparable`;
- `compareTo` должен быть согласован с `equals`, иначе `TreeSet`/`TreeMap`
  будут считать разные объекты одним ключом.

<details>
<summary>Почему `HashSet` может «потерять» элемент после изменения поля?</summary>

`HashSet` хранит элемент в бакете по `hashCode`, вычисленному при вставке. Если
изменить поле, участвующее в hashCode, элемент останется в старом бакете, а
поиск пойдёт в новый. `contains` вернёт false, `remove` не найдёт. Ключи в
HashMap должны быть immutable или не меняться, пока находятся в map.
</details>

## Autoboxing и перегрузки

```java
Integer a = 127, b = 127;
System.out.println(a == b);      // true — кэш -128..127
Integer c = 128, d = 128;
System.out.println(c == d);      // false
```

- кэш `Integer`/`Long`/`Short`/`Byte`/`Character` — от -128 до 127;
- `Boolean` кэширует оба значения;
- `==` сравнивает ссылки, `equals` — значения;
- unboxing `null` даёт NPE, часто неожиданно в тернарном операторе;
- перегрузка с `int`/`Integer`/`long` может выбрать не тот метод;
- `List<Integer>.remove(1)` вызывает `remove(int index)`, а не удаление объекта;
  используйте `remove(Integer.valueOf(1))`.

<details>
<summary>Почему `false ? 1 : null` бросает NPE?</summary>

Тернарный оператор с `int` и `null` имеет тип `Integer`; при вычислении
результата происходит unboxing `null`. Если бы обе ветви были ссылочными, NPE
не было бы. Это классическая ловушка в логах и DTO.
</details>

## Коллекции: устройство и последствия

### HashMap

- индекс: `(n - 1) & (h ^ (h >>> 16))`, где `n` — степень двойки;
- начальная ёмкость 16, load factor 0.75, resize удваивает таблицу;
- при коллизии — связный список; при длине 8 и ёмкости ≥ 64 — red-black tree;
- при уменьшении до 6 — обратно в список;
- capacity лучше задавать заранее: `new HashMap<>(expected / 0.75f + 1)`;
- `HashMap` не потокобезопасен; `ConcurrentHashMap` — да.

<details>
<summary>Почему ёмкость HashMap — степень двойки?</summary>

Чтобы заменить дорогой `%` на быстрый `&` при условии, что `n` — степень
двойки. Поэтому при resize ёмкость удваивается, а не увеличивается на
произвольное число.
</details>

### ConcurrentHashMap

- не блокирует всю map: CAS для пустых бакетов, `synchronized` на бакете при
  коллизии;
- **не допускает null** ни в ключах, ни в значениях: иначе нельзя отличить
  «нет значения» от «значение null» в конкурентном сценарии;
- итераторы weakly consistent: не бросают `ConcurrentModificationException`,
  но могут не увидеть изменения;
- `size()` — приблизительная оценка, не атомарный snapshot;
- `computeIfAbsent` не должен выполнять долгие/блокирующие операции: он держит
  бакет.

### Остальные ловушки

- `ArrayList` — массив с ростом в 1.5 раза; `LinkedList` почти всегда проигрывает
  по памяти и locality, кроме частых вставок/удалений в середине через iterator;
- fail-fast итераторы (`ArrayList`, `HashMap`) бросают
  `ConcurrentModificationException` при структурном изменении;
- `Arrays.asList` возвращает **фиксированный по размеру** список, связанный с
  массивом; `List.of` — неизменяемый;
- `subList` — view, изменения отражаются в родителе; структурное изменение
  родителя ломает view;
- `List.of(...).contains(null)` бросает NPE;
- `Map.of` не гарантирует порядок; для порядка — `LinkedHashMap`;
- `Stream.toList()` возвращает unmodifiable список, `Collectors.toList()` — нет
  (детали зависят от реализации).

## Optional

- предназначен для **возвращаемого значения**, не для полей/параметров;
- `Optional.of(null)` — NPE, `ofNullable` — пустой;
- `orElse` вычисляет аргумент всегда, `orElseGet` — лениво;
- `map`/`flatMap` не разворачивают вложенные Optional автоматически;
- `get()` без проверки — антипаттерн; используйте `orElseThrow`;
- `Optional` не сериализуется и не должен быть полем JPA-сущности.

## Лабы

- `core/.../types/EmailAddress.java` — контракт equals/hashCode.
- `core/.../types/Stack.java` — generics, PECS, расширение массива.

Тесты: `EmailAddressTest`, `StackTest`.

## Вопросы на собесе

1. Почему `List<Number>` нельзя присвоить `List<Integer>`?
2. Что такое PECS и приведите пример.
3. Как erasure влияет на перегрузку и `instanceof`?
4. Почему `equals` через `instanceof` может нарушить симметрию?
5. Почему `HashMap` требует степень двойки?
6. Что происходит при коллизии в HashMap?
7. Почему в `ConcurrentHashMap` нет null?
8. Чем `Arrays.asList` отличается от `List.of`?
9. Почему `Integer 127 == 127`, а `128 == 128` — нет?
10. Когда `Optional.orElse` опасен?

<details>
<summary>Ответы кратко</summary>

1. Инвариантность: иначе в список целых можно положить Double через ссылку на
   List<Number>.
2. Producer extends, Consumer super. `copy(List<? super T>, List<? extends T>)`.
3. Erasure убирает generic-параметры в runtime; нельзя `instanceof List<String>`,
   нельзя перегрузить методы только по generic-типу; появляются bridge methods.
4. `instanceof` пропускает подклассы; если подкласс переопределяет equals
   иначе, симметрия ломается. Решение: `getClass()` или final-класс.
5. Для замены `%` на `&`: `(n-1) & hash`. Поэтому n — степень двойки.
6. Сначала список в бакете; при длине 8 и capacity ≥ 64 — дерево (red-black),
   при 6 — обратно список.
7. Нельзя отличить отсутствие ключа от null в конкурентном сценарии; null
   ломает атомарные операции и `computeIfAbsent`.
8. `Arrays.asList` — фиксированный размер, view на массив, допускает null;
   `List.of` — неизменяемый, не допускает null.
9. Integer cache -128..127; 128 создаёт новые объекты, `==` сравнивает ссылки.
10. `orElse` вычисляет аргумент всегда, даже если значение есть; для дорогого
    fallback — `orElseGet`.
</details>
