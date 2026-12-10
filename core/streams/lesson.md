# Functional Programming & Stream API

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Functional interfaces, lambdas, and method references](#1-functional-interfaces-lambdas-and-method-references)
- [2. `Optional` basics and chaining](#2-optional-basics-and-chaining)
- [3. Stream basics and pipeline internals](#3-stream-basics-and-pipeline-internals)
- [4. `reduce` vs `collect` and `Collectors`](#4-reduce-vs-collect-and-collectors)
- [5. Primitive streams and boxing overhead](#5-primitive-streams-and-boxing-overhead)
- [6. Stream Gatherers (Java 24+)](#6-stream-gatherers-java-24)
- [7. Ordering, `Spliterator` splitting, and parallel streams](#7-ordering-spliterator-splitting-and-parallel-streams)
- [Exercises](#exercises)

## 1. Functional interfaces, lambdas, and method references

### Functional interfaces

A **functional interface** is any interface with exactly one abstract method (it can still have `default`, `static`, or `Object` methods). Mark your own with `@FunctionalInterface` so `javac` rejects a second abstract method by mistake:

```java
@FunctionalInterface
interface Formatter {
    String format(String input);
}
```

### Lambda syntax

A lambda is a compact way to implement a functional interface inline: `(parameters) -> body`.

```java
// Full form (explicit parameter types + block body with return)
Formatter f1 = (String s) -> {
    return s.trim().toUpperCase();
};

// Inferred parameter type + single expression (implicit return)
Formatter f2 = (s) -> s.trim().toUpperCase();

// Single parameter with inferred type: parentheses are optional
Formatter f3 = s -> s.trim().toUpperCase();

// Zero parameters: empty parentheses are required
Runnable r = () -> System.out.println("running");

// Multiple parameters: parentheses are required
Comparator<String> byLength = (a, b) -> Integer.compare(a.length(), b.length());
```

### Built-in functional interfaces (`java.util.function`)

You rarely need to define your own functional interfaces. Almost every JDK API uses these four:

| Interface | Signature | Purpose | Example |
| --- | --- | --- | --- |
| `Predicate<T>` | `boolean test(T t)` | Yes/no condition | `s -> s.length() > 3` |
| `Function<T, R>` | `R apply(T t)` | Transform `T` to `R` | `s -> s.length()` |
| `Consumer<T>` | `void accept(T t)` | Side effect, returns nothing | `s -> System.out.println(s)` |
| `Supplier<T>` | `T get()` | Produce a value from nothing | `() -> new ArrayList<>()` |

Common two-argument and specialized variants follow the same naming: `BiFunction<T, U, R>`, `BiPredicate<T, U>`, `BiConsumer<T, U>`, `UnaryOperator<T>` (same as `Function<T, T>`), and `BinaryOperator<T>` (same as `BiFunction<T, T, T>`). Primitive versions like `IntPredicate` and `ToIntFunction<T>` avoid boxing.

### Method references (`::`)

When a lambda does nothing except call one existing method, replace it with a method reference:

| Kind | Lambda | Method reference |
| --- | --- | --- |
| Static method | `s -> Integer.parseInt(s)` | `Integer::parseInt` |
| Bound instance (specific object) | `s -> System.out.println(s)` | `System.out::println` |
| Unbound instance (1st arg is receiver) | `s -> s.toLowerCase()` | `String::toLowerCase` |
| Constructor / array constructor | `() -> new ArrayList<>()` | `ArrayList::new` / `String[]::new` |

Watch out for bound receivers: writing `expensiveObj()::process` calls `expensiveObj()` immediately when the reference is created, not when the method runs later.

### Composing functions and predicates

Standard functional interfaces have default methods for chaining:

```java
Predicate<String> nonBlank = Predicate.not(String::isBlank);
Predicate<String> shortWord = s -> s.length() <= 5;
Predicate<String> valid = nonBlank.and(shortWord);

Function<String, String> trim = String::trim;
Function<String, Integer> length = String::length;
Function<String, Integer> trimmedLength = trim.andThen(length); // trim first, then length
// length.compose(trim) does the exact same thing (runs argument first)
```

### Under the hood: `effectively final` and `invokedynamic`

Three rules separate lambdas from anonymous inner classes:

1. **Effectively final capture.** A lambda can read local variables from the enclosing method only if those variables are never reassigned after initialization. Local variables live on the stack, while the lambda can outlive the method on the heap, so Java copies the variable's value rather than sharing a mutable slot.
2. **`this` means the enclosing class.** Inside a lambda, `this` refers to the surrounding object, not the lambda itself.
3. **`invokedynamic`, not a generated `.class` file.** Lambdas compile to a private synthetic method plus an `invokedynamic` call to `LambdaMetafactory`. A **non-capturing** lambda (one that uses no local variables or `this`) is allocated once and reused across calls.

Standard functional interfaces do not declare checked exceptions. If a lambda calls a method that throws `IOException`, wrap it in `UncheckedIOException` inside a small helper method or return a result value (`Optional` or a sealed `Result`).

## 2. `Optional` basics and chaining

`Optional<T>` is a container that holds either one non-null value or nothing. Its job is to make "might be absent" explicit in method return types.

### Creating and reading an `Optional`

```java
Optional<String> present = Optional.of("hello");          // throws NPE if null!
Optional<String> maybe   = Optional.ofNullable(rawInput); // empty if rawInput is null
Optional<String> empty   = Optional.empty();

// Reading a value safely
String a = maybe.orElse("default");
String b = maybe.orElseGet(() -> computeDefault());
String c = maybe.orElseThrow(); // throws NoSuchElementException if empty
String d = maybe.orElseThrow(() -> new IllegalStateException("missing"));

// Running side effects
maybe.ifPresent(val -> System.out.println(val));
maybe.ifPresentOrElse(
        val -> System.out.println("Found: " + val),
        () -> System.out.println("Not found")
);
```

**The `orElse` trap:** `maybe.orElse(computeDefault())` ALWAYS calls `computeDefault()`, even when `maybe` already has a value, because Java evaluates method arguments before calling `orElse`. Use `orElse` for constants; use `orElseGet(supplier)` for anything that computes or allocates.

### Chaining transformations

Instead of nested `if (opt.isPresent())` blocks, chain `map`, `flatMap`, `filter`, and `or`:

```java
// map: function returns a plain value (Address -> String)
// flatMap: function already returns an Optional (User -> Optional<Address>)
String city = findUser(id)
        .flatMap(User::address)
        .map(Address::city)
        .filter(c -> !c.isBlank())
        .or(() -> defaultCity()) // lazy fallback returning Optional<String>
        .orElse("Unknown");
```

Inside a stream of `Optional<T>`, `.flatMap(Optional::stream)` converts each `Optional` into a 0- or 1-element stream, unwrapping present values and dropping empties.

### Where NOT to use `Optional`

- **Fields and records:** adds wrapper allocation and breaks standard Java serialization (`Optional` is not `Serializable`).
- **Method parameters:** forces every caller to wrap arguments in `Optional.of(...)`; use overloaded methods instead.
- **Collections:** return `List.of()` or `Set.of()`, never `Optional<List<T>>`.

## 3. Stream basics and pipeline internals

A `Stream<T>` is a one-shot, lazy sequence of elements supporting functional transformations. Streams never modify their underlying collection, and once a terminal operation runs, the stream is consumed and cannot be reused.

### Creating streams

```java
Stream<String> fromList   = List.of("a", "b", "c").stream();
Stream<String> fromArray  = Arrays.stream(new String[]{"a", "b"});
Stream<String> fromValues = Stream.of("a", "b", "c");
Stream<String> empty      = Stream.empty();

// Infinite streams (always pair with limit or takeWhile!)
Stream<Integer> evens   = Stream.iterate(0, n -> n + 2);
Stream<Double>  randoms = Stream.generate(Math::random);

// Finite iterate (Java 9+, works like a for-loop)
Stream<Integer> underTen = Stream.iterate(0, n -> n < 10, n -> n + 2);
```

### Core intermediate and terminal operations

Every pipeline has three parts: **source -> 0+ intermediate ops -> 1 terminal op**.

Intermediate operations return another `Stream` and do zero work until the terminal operation runs:

- `filter(Predicate<T>)`: keep matching elements.
- `map(Function<T, R>)`: transform each element 1-to-1.
- `flatMap(Function<T, Stream<R>>)`: transform each element into a stream and flatten all of them into one stream (1-to-many).
- `distinct()`: remove duplicates (uses `equals`/`hashCode`).
- `sorted()` / `sorted(Comparator<T>)`: sort elements.
- `limit(n)` / `skip(n)`: take or skip `n` elements.
- `takeWhile(Predicate<T>)` / `dropWhile(Predicate<T>)`: take or drop while predicate holds (stops at the first failure on ordered streams).
- `peek(Consumer<T>)`: observe elements passing through (mainly for debugging).

Terminal operations trigger execution and produce a result (or side effect):

- `toList()` / `collect(Collector)`: gather elements into a collection or summary.
- `forEach(Consumer<T>)`: perform an action per element.
- `count()`, `min(comp)`, `max(comp)`.
- `findFirst()`, `findAny()` (return `Optional<T>`).
- `anyMatch(pred)`, `allMatch(pred)`, `noneMatch(pred)` (return `boolean`, short-circuiting).
- `reduce(...)`: combine all elements into one value.

Example combining `filter`, `map`, `sorted`, and `toList`:

```java
List<String> names = List.of("ada", "grace", "alan", "linus");

List<String> result = names.stream()
        .filter(n -> n.length() >= 4)
        .map(String::toUpperCase)
        .sorted()
        .toList();
// ["ALAN", "GRACE", "LINUS"]
```

Example of `flatMap` flattening nested lists:

```java
List<List<Integer>> nested = List.of(List.of(1, 2), List.of(3, 4));
List<Integer> flat = nested.stream()
        .flatMap(List::stream)
        .toList();
// [1, 2, 3, 4]
```

### Lazy vertical evaluation and stateful barriers

Streams do not build a hidden intermediate list after `filter` and another after `map`. Each element flows **vertically** through all stateless stages before the next element is pulled:

```java
var first = List.of("alpha", "beta", "gamma").stream()
        .peek(s -> System.out.println("filter: " + s))
        .filter(s -> s.length() == 4)
        .peek(s -> System.out.println("map: " + s))
        .map(String::toUpperCase)
        .findFirst();
```

`"gamma"` is never touched. `"alpha"` fails `filter`, `"beta"` passes `filter`, runs `map`, and `findFirst()` stops the pipeline immediately.

**Stateful operations** (`sorted()`, `distinct()`) change this. `sorted()` is a **full barrier**: it must buffer every upstream element before emitting the first sorted one. Calling `sorted()` on an infinite stream hangs or runs out of memory.

### `mapMulti` vs `flatMap`

When each input produces 0, 1, or 2 outputs, `flatMap` allocates a new `Stream` object per element. Java 16 added `mapMulti(BiConsumer<T, Consumer<R>>)`, which pushes results directly into a downstream `Consumer` with zero extra stream allocations:

```java
List<Integer> parsed = List.of("10", "bad", "42").stream()
        .<Integer>mapMulti((s, downstream) -> {
            try {
                downstream.accept(Integer.parseInt(s));
            } catch (NumberFormatException ignored) {
                // push nothing
            }
        })
        .toList();
```

Primitive variants (`mapMultiToInt`, `mapMultiToLong`, `mapMultiToDouble`) avoid boxing too.

## 4. `reduce` vs `collect` and `Collectors`

### `reduce` (immutable fold)

`reduce` folds all elements into a single immutable value using a `BinaryOperator`:

```java
List<Integer> nums = List.of(1, 2, 3, 4);

// 1-arg: returns Optional<T> (handles empty stream)
Optional<Integer> max = nums.stream().reduce(Integer::max);

// 2-arg: starts from an identity value and returns T directly
int sum = nums.stream().reduce(0, Integer::sum);

// 3-arg: identity + accumulator + combiner (when accumulator type U differs from element type T)
int totalLength = List.of("hi", "java").stream()
        .reduce(0, (acc, s) -> acc + s.length(), Integer::sum);
```

Two rules matter if a stream ever runs in parallel:

1. **Identity must be a true identity:** `op.apply(identity, x) == x`. Using `10` as the identity for addition works by accident sequentially and silently adds `10` per thread in parallel.
2. **Operator must be associative** (`(a op b) op c == a op (b op c)`) and **never mutate a container** inside `reduce`.

### `collect` and built-in `Collectors`

When building a mutable container (`List`, `Set`, `Map`, `StringBuilder`), use `collect`.

```java
// Basic collectors
List<String> unmodifiable = stream.toList(); // Java 16+, unmodifiable, allows null
List<String> mutable      = stream.collect(Collectors.toCollection(ArrayList::new));
Set<String>  set          = stream.collect(Collectors.toSet());
String       csv          = stream.collect(Collectors.joining(", ", "[", "]"));

// toMap: always pass a merge function if keys can collide!
Map<String, Integer> wordLengths = words.stream()
        .collect(Collectors.toMap(
                w -> w,
                String::length,
                (existing, replacement) -> existing // prevents IllegalStateException on duplicate keys
        ));
```

Note two `toMap` traps: duplicate keys without a merge function throw `IllegalStateException`, and `null` values throw `NullPointerException`.

### Grouping, partitioning, and `teeing`

`groupingBy` groups elements into a `Map<K, List<T>>`. `partitioningBy` splits elements into a `Map<Boolean, List<T>>` (always containing both `true` and `false` keys). Both accept a **downstream collector** to aggregate each bucket in one pass:

```java
// Group into Map<String, List<Employee>>
Map<String, List<Employee>> byDept = employees.stream()
        .collect(Collectors.groupingBy(Employee::dept));

// Count per department
Map<String, Long> countByDept = employees.stream()
        .collect(Collectors.groupingBy(Employee::dept, Collectors.counting()));

// Filter INSIDE groupingBy so empty departments stay in the map
Map<String, Double> avgActiveSalary = employees.stream()
        .collect(Collectors.groupingBy(
                Employee::dept,
                Collectors.filtering(Employee::active,
                        Collectors.averagingDouble(Employee::salary))
        ));
```

`Collectors.teeing(c1, c2, merger)` (Java 12+) feeds every element to two collectors in a single pass and combines their results:

```java
record MinMax(int min, int max) {}

MinMax stats = nums.stream().collect(Collectors.teeing(
        Collectors.minBy(Integer::compareTo),
        Collectors.maxBy(Integer::compareTo),
        (min, max) -> new MinMax(min.orElseThrow(), max.orElseThrow())
));
```

### Custom `Collector<T, A, R>`

A `Collector<T, A, R>` defines input `T`, mutable accumulator `A`, and result `R` through four functions:

- `supplier()`: creates a fresh `A`
- `accumulator()`: adds one `T` into `A`
- `combiner()`: merges two `A` instances (used by parallel streams)
- `finisher()`: turns `A` into `R` (omitted when `Characteristics.IDENTITY_FINISH` is set)

```java
Collector<String, StringJoiner, String> bracketed = Collector.of(
        () -> new StringJoiner(", ", "[", "]"), // supplier
        StringJoiner::add,                      // accumulator
        StringJoiner::merge,                    // combiner
        StringJoiner::toString                  // finisher
);
```

## 5. Primitive streams and boxing overhead

`Stream<Integer>` boxes every `int` into a 16-byte heap object and unboxes it for math. On large numeric pipelines, boxing dominates CPU and GC.

Use `IntStream`, `LongStream`, and `DoubleStream` instead:

```java
int sum = IntStream.rangeClosed(1, 100).sum();

IntSummaryStatistics stats = List.of("ada", "grace", "alan").stream()
        .mapToInt(String::length)
        .summaryStatistics(); // count, sum, min, max, average in one pass

List<Integer> boxed = IntStream.range(0, 5).boxed().toList();
```

## 6. Stream Gatherers (Java 24+)

`Collector` lets you write custom **terminal** operations. Java 24 (included in Java 25 LTS) added `Stream.gather(Gatherer<T, A, R>)` for custom **intermediate** operations.

### Built-in `Gatherers`

`java.util.stream.Gatherers` includes five built-in operations:

```java
// Batch into fixed-size chunks: [[1, 2], [3, 4], [5]]
List<List<Integer>> chunks = Stream.of(1, 2, 3, 4, 5)
        .gather(Gatherers.windowFixed(2))
        .toList();

// Sliding windows: [[1, 2, 3], [2, 3, 4], [3, 4, 5]]
List<List<Integer>> windows = Stream.of(1, 2, 3, 4, 5)
        .gather(Gatherers.windowSliding(3))
        .toList();

// Running prefix scan: [1, 3, 6, 10]
List<Integer> runningSums = Stream.of(1, 2, 3, 4)
        .gather(Gatherers.scan(() -> 0, Integer::sum))
        .toList();
```

Two more built-ins:

- `Gatherers.fold(initial, folder)`: stateful many-to-one intermediate reduction emitting one final value downstream.
- `Gatherers.mapConcurrent(maxConcurrency, mapper)`: maps elements concurrently on **virtual threads** with bounded concurrency while keeping encounter order (built for I/O-bound work).

### Writing a custom `Gatherer<T, A, R>`

A `Gatherer` has an optional `initializer` (private state `A`), an `integrator` (handles each `(state, element, downstream)` and returns `true` to keep going or `false` to short-circuit), an optional `combiner` (for parallel streams), and an optional `finisher` (flushes leftover state at the end).

Example: `distinctBy(keyExtractor)` to deduplicate objects by one field:

```java
static <T, K> Gatherer<T, Set<K>, T> distinctBy(Function<? super T, ? extends K> keyExtractor) {
    return Gatherer.ofSequential(
            HashSet::new,
            Gatherer.Integrator.ofGreedy((seen, element, downstream) -> {
                if (seen.add(keyExtractor.apply(element))) {
                    return downstream.push(element);
                }
                return true;
            })
    );
}
```

Use `Gatherer.Integrator.ofGreedy(...)` when the integrator never short-circuits on its own, or `Gatherer.Integrator.of(...)` when it can return `false` early to stop upstream.

## 7. Ordering, `Spliterator` splitting, and parallel streams

Calling `.parallelStream()` or `.parallel()` splits the source via its `Spliterator.trySplit()` and schedules chunks on **`ForkJoinPool.commonPool()`** (`availableProcessors() - 1` worker threads plus the caller).

How well a source splits depends on the data structure:

| Source | Splitting cost | Parallel suitability |
| --- | --- | --- |
| `ArrayList`, arrays, `IntStream.range` | `O(1)` midpoint split (`SIZED` + `SUBSIZED`) | Excellent |
| `HashSet`, `TreeSet`, `ConcurrentHashMap` | Good (bucket / tree splits) | Good |
| `LinkedList`, `Stream.iterate`, `BufferedReader.lines` | `O(n)` sequential traversal | Poor |

### Encounter order and `unordered()`

On an ordered source (`List`), operations like `limit(n)`, `skip(n)`, and `distinct()` must coordinate across threads to preserve encounter order. Calling `.unordered()` drops that constraint when order does not matter.

### When parallel streams hurt

1. **Small datasets or cheap operations:** splitting and merging cost more than the work itself.
2. **Blocking I/O:** every parallel stream shares `ForkJoinPool.commonPool()`. Blocking those threads on HTTP or DB calls starves other parallel streams and `CompletableFuture`s. Use `Gatherers.mapConcurrent(...)` for concurrent I/O instead.
3. **Shared mutable state:** never mutate an external `ArrayList` or counter inside `forEach` on a parallel stream. Keep lambdas stateless.

---

# Exercises

Work through these in `core/streams/`. Create a `src/` folder if you want to mirror earlier chapters, or place the files directly in `core/streams/` and compile/run with `javac` and `java`.

## Exercise 1: Lambdas, method references, composition, and `Optional`

Create `LambdaOptionalLab.java`:

1. **Functional composition:** Write two `Predicate<String>` lambdas (`notBlank` using `Predicate.not(String::isBlank)` and `maxFiveChars`), combine them with `.and(...)`, and test them against `"java"`, `"   "`, and `"streams"`. Chain `Function<String, String>` (`String::trim`) and `Function<String, Integer>` (`String::length`) using `.andThen(...)`.
2. **Non-capturing vs capturing lambdas:** Write `static Runnable nonCapturing()` returning `() -> {}` and `static Runnable capturing(String tag)` returning `() -> { if (tag.isEmpty()) System.out.println(tag); }`. Compare `nonCapturing() == nonCapturing()` vs `capturing("a") == capturing("a")`, then inspect `javap -p -c LambdaOptionalLab` to spot `invokedynamic`.
3. **`Optional` chaining & `orElse` trap:**
   - Write `static String expensiveDefault()` that prints `"computed default"` and returns `"fallback"`. Call `Optional.of("present").orElse(expensiveDefault())` vs `Optional.of("present").orElseGet(LambdaOptionalLab::expensiveDefault)`.
   - Given a `List<Optional<String>>` with present and empty values, extract all non-blank strings in uppercase using `.flatMap(Optional::stream)`.

**Done when:** you have composed predicates/functions, observed `invokedynamic` and lambda reuse, seen `orElse` evaluate eagerly, and unwrapped `List<Optional<String>>`.

## Exercise 2: Core stream pipeline, lazy evaluation, and `mapMulti`

Create `PipelineLab.java`:

1. **Core operations:** Given `List.of(List.of("ada", "al"), List.of("grace", "linus", "al"))`, flatten it with `flatMap`, remove duplicates (`distinct`), keep names with length >= 3 (`filter`), uppercase them (`map`), sort alphabetically (`sorted`), and collect with `.toList()`.
2. **Lazy vertical fusion vs stateful barrier:**
   - Stream `List.of("a", "bb", "ccc", "dddd", "eeeee")`, add `peek` before `filter(s -> s.length() >= 3)` and before `map(String::toUpperCase)`, and finish with `findFirst()`. Confirm `"dddd"` and `"eeeee"` are never visited.
   - Insert `.sorted(Comparator.reverseOrder())` before `findFirst()` and confirm every element is now visited first.
3. **`mapMultiToInt`:** Given `List.of("10", "x", "25", "-4", "7")`, parse valid positive integers using `mapMultiToInt` and print their `IntSummaryStatistics`.

**Done when:** you have run the core operations, contrasted short-circuiting with and without `sorted()`, and computed `IntSummaryStatistics` via `mapMultiToInt`.

## Exercise 3: `reduce`, `Collectors`, `teeing`, and a custom `Collector`

Create `CollectorsLab.java`:

1. Define `record Order(String customer, String category, int cents, boolean refunded) {}` with 8+ sample orders across 3 customers and 2 categories (include one customer whose orders are all refunded).
2. Compute total non-refunded cents using `reduce(0, Integer::sum)` after `filter` and `map`.
3. Compare `.filter(o -> !o.refunded())` before `groupingBy(Order::customer, Collectors.summingInt(Order::cents))` vs `Collectors.filtering(o -> !o.refunded(), Collectors.summingInt(Order::cents))` inside `groupingBy`. Confirm the all-refunded customer stays in the map with `0` only in the second version.
4. Use `Collectors.teeing` to compute both total non-refunded revenue and count of refunded orders in one pass into `record Report(int revenueCents, long refundedCount) {}`.
5. Implement a custom `Collector<Integer, ?, Double>` using `Collector.of(...)` that computes the **trimmed mean** (drops the single lowest and single highest value, then averages the rest; returns `0.0` if fewer than 3 elements). Verify it returns the same result on both sequential and `.parallelStream()`.

**Done when:** your `reduce`, `groupingBy`/`filtering`, `teeing`, and sequential/parallel custom `Collector` all produce the right results.

## Exercise 4: Stream Gatherers (Java 24+)

Create `GathererLab.java`:

1. **Built-in `windowSliding` and `scan`:**
   - Compute 3-day moving averages of `List.of(12, 15, 18, 22, 19, 14, 10)` using `Gatherers.windowSliding(3)`.
   - Compute running cumulative sums of `List.of(5, 10, -3, 8)` using `Gatherers.scan(() -> 0, Integer::sum)`.
2. **Custom greedy gatherer (`distinctBy`):** Implement `distinctBy(Function<? super T, ? extends K> keyExtractor)` using `Gatherer.ofSequential` and `Gatherer.Integrator.ofGreedy`. Test it on `record User(int id, String email) {}` with duplicate emails.
3. **Short-circuiting gatherer (`takeUntil`):** Implement `takeUntil(Predicate<T> stopPredicate)` that emits elements including the first match, then returns `false` from the integrator. Test on `Stream.iterate(1, n -> n + 1)` stopping at `n == 5` and verify it terminates with `[1, 2, 3, 4, 5]`.
4. **Concurrent I/O (`mapConcurrent`):** Map 10 integers through a function that calls `Thread.sleep(150)` and returns `"item-" + n`. Compare wall-clock time using `Gatherers.mapConcurrent(5, ...)` (~300ms) vs sequential `.map(...)` (~1500ms) and verify output order stays `[item-1 .. item-10]`.

**Done when:** all four gatherer tasks run cleanly and `takeUntil` terminates the infinite stream.

## Exercise 5: Parallel streams, `Spliterator` splitting, and boxing cost

Create `ParallelLab.java`:

1. **Broken `reduce` identity:** Sum `IntStream.rangeClosed(1, 1000).boxed()` with `.reduce(10, Integer::sum)` sequentially, then with `.parallel().reduce(10, Integer::sum)`. Compare both outputs.
2. **Spliterator splitting:** Fill an `ArrayList<Long>` and a `LinkedList<Long>` with `2_000_000` numbers. After a quick warmup, time a parallel sum on both and compare against `LongStream.rangeClosed(1, 2_000_000).parallel().sum()`.
3. **Boxing overhead:** Time summing `5_000_000` numbers with `Stream<Long>` (`Long::sum`) vs `LongStream` (`sum()`).

**Done when:** you have seen the parallel `reduce` identity bug and measured both splitting cost and boxing overhead.
