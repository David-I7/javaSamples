# Generics

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Generic declarations: the non-obvious parts](#1-generic-declarations-the-non-obvious-parts)
- [2. Type bounds, multiple bounds, and recursive bounds](#2-type-bounds-multiple-bounds-and-recursive-bounds)
- [3. Variance: invariance, covariance, and contravariance](#3-variance-invariance-covariance-and-contravariance)
- [4. Wildcards, PECS, and wildcard capture](#4-wildcards-pecs-and-wildcard-capture)
- [5. Type inference and target typing](#5-type-inference-and-target-typing)
- [6. Type erasure and bridge methods](#6-type-erasure-and-bridge-methods)
- [7. Raw types, heap pollution, and `@SafeVarargs`](#7-raw-types-heap-pollution-and-safevarargs)
- [8. Generic restrictions and type tokens](#8-generic-restrictions-and-type-tokens)
- [Exercises](#exercises)

## 1. Generic declarations: the non-obvious parts

You already know how to write `class Box<T>`, `interface Repo<ID, E>`, and `<T> T identity(T x)`. Three rules still trip up experienced Java developers:

- **Explicit type witnesses need a qualifier.** When `javac` cannot infer a generic method's type argument, supply it before the method name using a qualifier (`ClassName.<T>method()`, `obj.<T>method()`, or `this.<T>method()`):

```java
List<String> empty = Collections.<String>emptyList();
```

Writing `<String>helper()` without a qualifier (even inside the same class) is a syntax error. You must write `this.<String>helper()` or `MyClass.<String>helper()`.

- **Generic constructors.** A non-generic class can declare a generic constructor, and a generic class can declare a constructor with its own separate type parameter:

```java
class AuditEntry {
    private final String text;

    <T extends CharSequence> AuditEntry(T source) {
        this.text = source.toString();
    }
}
```

- **No class type parameters in `static` members.** A class's `<T>` belongs to each instance, not the class as a whole. A `static` field cannot have type `T`, and a `static` method must declare its own `<T>` before its return type.

## 2. Type bounds, multiple bounds, and recursive bounds

### Multiple bounds and erasure order

A type parameter can have multiple bounds joined with `&`:

```java
static <T extends Number & Comparable<T> & Serializable> double maxDouble(T a, T b) {
    return a.compareTo(b) >= 0 ? a.doubleValue() : b.doubleValue();
}
```

Two rules apply:

1. **At most one class bound, and it must come first.** Putting an interface before a class (`<T extends Serializable & Number>`) is a compile error.
2. **Erasure uses the leftmost bound.** Above, `T` erases to `Number` in bytecode. If you flip the order of two interface bounds, the erased method descriptor in bytecode changes, which can break binary compatibility. That is why `Collections.max` in the JDK is declared `<T extends Object & Comparable<? super T>>` instead of `<T extends Comparable<? super T>>`: putting `Object` first kept its erased bytecode signature as `max(Collection) -> Object` from Java 1.4.

### Recursive bounds (F-bounded polymorphism)

A type parameter can reference itself in its own bound. The JDK's `Enum` class uses this pattern:

```java
public abstract class Enum<E extends Enum<E>> implements Comparable<E>
```

That bound guarantees an enum subtype `Color` is only comparable to `Color`, not to `DayOfWeek`.

When writing generic methods over `Comparable`, prefer `<T extends Comparable<? super T>>` instead of `<T extends Comparable<T>>`. Real classes often inherit `Comparable` from a supertype. For example, `java.time.LocalDate` implements `Comparable<ChronoLocalDate>`, NOT `Comparable<LocalDate>`. A method declared `<T extends Comparable<T>>` rejects `List<LocalDate>`, while `<T extends Comparable<? super T>>` accepts it.

Recursive bounds also solve fluent builder inheritance, where a subclass builder needs inherited methods to return the subclass type rather than the base builder:

```java
abstract class RequestBuilder<B extends RequestBuilder<B>> {
    private String url;

    public B url(String url) {
        this.url = url;
        return self();
    }

    protected abstract B self();
}

final class HttpBuilder extends RequestBuilder<HttpBuilder> {
    private int timeoutMs;

    public HttpBuilder timeout(int ms) {
        this.timeoutMs = ms;
        return this;
    }

    @Override
    protected HttpBuilder self() {
        return this;
    }
}
```

Now `new HttpBuilder().url("https://example.com").timeout(500)` compiles because `url(...)` returns `HttpBuilder`, not `RequestBuilder`.

## 3. Variance: invariance, covariance, and contravariance

Suppose `Integer` is a subtype of `Number`. **Variance** answers one question: does that subtyping relationship carry over to compound types built from them, like `Integer[]` vs `Number[]` or `List<Integer>` vs `List<Number>`?

To keep variance straight, always separate two questions:

1. **What container can I assign to the variable?** (This is the variance.)
2. **What elements can I `add()` or `get()` on that variable?**

| Variance | Rule (given `Integer <: Number`) | Safe operation | Java examples |
| --- | --- | --- | --- |
| **Covariance** | `C<Integer> <: C<Number>` (narrower -> broader) | Reading / producing | `Integer[]` as `Number[]`, covariant override returns, `List<? extends Number>` |
| **Contravariance** | `C<Number> <: C<Integer>` (broader -> narrower) | Writing / consuming | `List<? super Integer>`, `Comparator<? super Integer>`, `Consumer<? super Integer>` |
| **Invariance** | No subtyping either way | Both reading and writing | `List<Integer>` vs `List<Number>` (all Java generics by default) |

### Covariance (`? extends`): pass a narrower list, read safely

- **What list you can assign:** any `List` of `Number` or a subtype (`List<Number>`, `List<Integer>`, `List<Double>`).
- **What you can read:** `Number`. Every subtype of `Number` is a `Number`, so reading is always safe.
- **What you can insert:** **nothing** (except `null`). Not even an `Integer` or `Double`. The variable might point to a `List<Double>` at runtime, so `add(42)` would corrupt it:

```java
List<Double> doubles = new ArrayList<>(List.of(3.14));
List<? extends Number> nums = doubles; // legal (covariant assignment)
Number n = nums.get(0);                // legal (reading)
nums.add(42);                          // compile error! nums might be List<Double>
```

Java also uses covariance in arrays and overriding method return types (a subclass override can return `Integer` where the superclass returns `Number`).

### Contravariance (`? super`): pass a broader list, write safely

- **What list you can assign:** any `List` of `Integer` or a supertype (`List<Integer>`, `List<Number>`, `List<Object>`).
- **What you can insert:** **`Integer`** (and any subtype of `Integer` if the type were not `final`), NOT supertypes like `Number` or `Object`. The variable might point to a `List<Integer>` at runtime, which accepts `42` but cannot hold `3.14` or `"hello"`.
- **What you can read:** you **can** read, you just only get `Object` back, because the underlying list might be a `List<Object>`:

```java
List<Object> objs = new ArrayList<>(List.of("hello"));
List<? super Integer> sink = objs; // legal (contravariant assignment)
sink.add(42);                      // legal (Integer fits in Integer, Number, or Object)
sink.add(3.14);                    // compile error! sink might be List<Integer>
Object x = sink.get(0);            // legal, but only as Object
```

The same idea applies to `Comparator<Number>` sorting a `List<Integer>`: a comparator that handles any `Number` can safely consume two `Integer`s.

### Invariance: read and write the exact type

If a mutable container supports both reading and writing `T`, neither covariance nor contravariance is safe:

- Covariance breaks writes (`42` into `List<Double>`).
- Contravariance breaks typed reads (`"hello"` out of `List<Object>` where `Integer` was expected).

So Java makes all parameterized generic types **invariant** by default: `List<Integer>` is neither a subtype nor a supertype of `List<Number>`.

### Why Java arrays and generics differ

Java arrays were designed in Java 1.0 before generics existed, so arrays and generics ended up with opposite rules:

- **Arrays are covariant and reified.** `Integer[]` is a subtype of `Number[]`, and the array carries its runtime element type. Assigning a `Double` into a `Number[]` backed by an `Integer[]` compiles and fails at runtime with `ArrayStoreException`:

```java
Integer[] ints = new Integer[2];
Number[] nums = ints; // compiles (covariant)
nums[0] = 3.14;       // throws ArrayStoreException at runtime
```

- **Generics are invariant and erased.** `List<Integer>` is NOT a subtype of `List<Number>`. Because generics erase type arguments at runtime, the JVM could not throw `ArrayStoreException` on `nums.add(3.14)`. The bad `Double` would sit inside a `List<Integer>` until some unrelated code later read an element and crashed with `ClassCastException`. Invariance moves that failure to compile time.

Two quick clarifications:

- **Outer container subtyping still works.** `ArrayList<Integer>` is a subtype of `List<Integer>`, which is a subtype of `Collection<Integer>`. Only the type argument is invariant.
- **Use-site variance.** Java keeps generic types invariant at declaration time (`interface List<E>`) and lets you opt into covariance (`? extends`) or contravariance (`? super`) at each call site. Languages like Kotlin (`out`/`in`) also support declaration-site variance; Java relies on wildcards at the use site, which we cover next.

## 4. Wildcards, PECS, and wildcard capture

Invariance is safe, but too rigid for reusable APIs. A method taking `List<Number>` cannot accept `List<Integer>` or `List<Double>`. Wildcards opt back into controlled variance at the use site:

| Wildcard | Variance | What you can read | What you can write |
| --- | --- | --- | --- |
| `List<? extends T>` | Covariant | `T` (or supertypes of `T`) | Only `null` |
| `List<? super T>` | Contravariant | `Object` | `T` (and subtypes of `T`) or `null` |
| `List<?>` | Unbounded | `Object` | Only `null` |

### PECS: Producer Extends, Consumer Super

Think from the perspective of the parameter inside your method:

- If the parameter **produces** `T` values that your method reads from, use `? extends T`.
- If the parameter **consumes** `T` values that your method writes into, use `? super T`.
- If your method both reads and writes `T` on the same parameter, use exact `T` (no wildcard).

`Collections.copy` is the textbook example:

```java
public static <T> void copy(List<? super T> dest, List<? extends T> src) {
    for (int i = 0; i < src.size(); i++) {
        dest.set(i, src.get(i));
    }
}
```

`src` produces elements (so `List<Integer>` works when `T` is `Number`), and `dest` consumes them (so `List<Object>` or `List<Number>` works).

Avoid wildcards in return types (like `List<? extends Number> compute()`). Returning a wildcard forces every caller to deal with wildcards in their local variables instead of getting a concrete type.

### Wildcard capture

Try writing a generic `swap` method that takes `List<?>`:

```java
static void swapBroken(List<?> list, int i, int j) {
    list.set(i, list.set(j, list.get(i))); // compile error!
}
```

Even though `list.get(i)` came from the exact same list, `javac` rejects `list.set(...)` because `list.get(i)` has type `Object` (or an unknown capture `CAP#1`) and `List<?>.set` refuses to accept anything except `null`.

The fix is **wildcard capture** via a private generic helper method:

```java
static void swap(List<?> list, int i, int j) {
    swapHelper(list, i, j);
}

private static <T> void swapHelper(List<T> list, int i, int j) {
    T tmp = list.get(i);
    list.set(i, list.get(j));
    list.set(j, tmp);
}
```

When `swap` calls `swapHelper(list, i, j)`, the compiler captures the unknown `?` as a concrete type variable `T` for the duration of `swapHelper`, making both `get` and `set` type-safe.

## 5. Type inference and target typing

Java infers type arguments from method arguments, constructor arguments, and the **target type** (the expected type of the surrounding assignment, return statement, or enclosing method call):

```java
// Target typing infers <String> from the variable type
List<String> names = Collections.emptyList();

// Target typing infers <Integer> from the method parameter type
process(Collections.emptyList()); // where process takes List<Integer>
```

Two practical inference traps:

1. **`var` + diamond (`<>`) infers `Object`.** Writing `var items = new ArrayList<>();` has no target type on the left and no constructor arguments on the right, so `javac` infers `ArrayList<Object>`. Always specify the type argument when using `var`: `var items = new ArrayList<String>();`.
2. **Diamond on anonymous classes.** Since Java 9, `new Comparator<>() { ... }` works as long as the inferred type is denotable (a normal class or interface type, not an anonymous intersection type).

## 6. Type erasure and bridge methods

Generics in Java are a compile-time feature. After type checking, `javac` erases generic type information:

1. Unbounded type parameters (`T`) become `Object`.
2. Bounded type parameters (`T extends Number & Comparable<T>`) become their leftmost bound (`Number`).
3. Parameterized types (`List<String>`) become raw types (`List`).
4. `javac` inserts synthetic `checkcast` bytecode instructions wherever a generic value is read as a more specific type.

Immediate consequences of erasure:

- `new ArrayList<String>().getClass() == new ArrayList<Integer>().getClass()` is `true`. Both are `java.util.ArrayList` at runtime.
- You cannot overload `void log(List<String> xs)` and `void log(List<Integer> xs)` in the same class because both erase to `log(Ljava/util/List;)V`.

### Bridge methods

Erasure creates a subtle problem with polymorphism. Consider:

```java
class Box<T> {
    private T value;
    public void set(T value) { this.value = value; }
    public T get() { return value; }
}

class StringBox extends Box<String> {
    @Override
    public void set(String value) {
        super.set(value.trim());
    }
}
```

After erasure:
- `Box.set` has bytecode signature `set(Ljava/lang/Object;)V`.
- `StringBox.set` has bytecode signature `set(Ljava/lang/String;)V`.

In JVM bytecode, those two methods do not have the same descriptor, so `StringBox.set(String)` would not override `Box.set(Object)` at all.

To preserve polymorphism, `javac` generates a hidden **bridge method** in `StringBox`:

```java
// Generated by javac (ACC_SYNTHETIC | ACC_BRIDGE):
public void set(Object value) {
    set((String) value); // checkcast java/lang/String, then invokes StringBox.set(String)
}
```

If someone accesses `StringBox` through a raw `Box` reference and calls `rawBox.set(123)`, the JVM dispatches to the bridge method, which executes `checkcast java/lang/String` and throws `ClassCastException` immediately instead of silently storing an `Integer`.

## 7. Raw types, heap pollution, and `@SafeVarargs`

### Raw types vs `List<?>` vs `List<Object>`

| Type | Accepts `List<String>`? | Can add `"hi"`? | Type-safe? |
| --- | --- | --- | --- |
| `List<Object>` | No | Yes | Yes |
| `List<?>` | Yes | No (only `null`) | Yes |
| `List` (raw) | Yes | Yes (unchecked warning) | No |

Raw types exist only so pre-Java 5 code keeps compiling. Never use raw types in new code.

### Heap pollution

**Heap pollution** happens when a variable of a parameterized type (like `List<String>`) points to an object that does not actually hold that type (for example, it contains an `Integer`).

The classic ways to cause heap pollution are raw types, unchecked casts, and **generic varargs**:

```java
static void dangerous(List<String>... lists) {
    Object[] arr = lists;          // legal: List[] is a subtype of Object[]
    arr[0] = List.of(42);          // no ArrayStoreException! Runtime type is List[], not List<String>[]
    String s = lists[0].getFirst(); // ClassCastException at a line with zero casts!
}
```

Why did `arr[0] = List.of(42)` not throw `ArrayStoreException`? Because varargs compiles `List<String>...` into a `List[]` array (Java cannot create a `List<String>[]` at runtime due to erasure). `List.of(42)` IS a `List`, so the array store succeeds and corrupts `lists[0]`.

### `@SafeVarargs`

When you write a generic varargs method (like `List.of` or `Arrays.asList`), callers get an unchecked warning unless you annotate the method with `@SafeVarargs`.

Only add `@SafeVarargs` when your method satisfies two rules:

1. It never writes anything into the varargs parameter array.
2. It never lets a reference to that varargs array escape (for example, returning it as `T[]` or passing it to untrusted code).

The compiler restricts `@SafeVarargs` to methods that cannot be overridden: `static` methods, `final` instance methods, `private` instance methods, and constructors. If a subclass could override the method, it could break the safety promise.

## 8. Generic restrictions and type tokens

Because of type erasure, Java forbids several operations on type parameters:

- **No primitive type arguments.** `List<int>` fails; use `List<Integer>` (or primitive streams like `IntStream`).
- **No `new T()` or `new T[10]`.** The JVM does not know what `T` is at runtime.
- **No `instanceof List<String>` on an arbitrary `Object`.** Use `obj instanceof List<?>` instead. (Note: `javac` allows `c instanceof List<String> list` only when the compile-time type of `c` already guarantees the type argument, such as `Collection<String>`.)
- **No generic exceptions.** `class ApiException<T> extends RuntimeException` is a compile error because `catch` blocks match exception types at runtime.

### Type tokens (`Class<T>`)

When a generic API needs to cast, instantiate, or allocate an array for `T` at runtime, pass a `Class<T>` token (or a factory like `Supplier<T>` / `IntFunction<T[]>`):

```java
class TypedRegistry {
    private final Map<Class<?>, Object> values = new HashMap<>();

    public <T> void put(Class<T> type, T instance) {
        values.put(Objects.requireNonNull(type), type.cast(instance));
    }

    public <T> T get(Class<T> type) {
        return type.cast(values.get(type));
    }
}
```

`type.cast(...)` performs a checked runtime cast without unchecked warnings.

### Super type tokens

`Class<T>` cannot represent parameterized types because `List<String>.class` does not exist. Libraries like Jackson (`TypeReference<T>`) and Gson (`TypeToken<T>`) work around erasure using a **super type token**:

```java
public abstract class TypeToken<T> {
    private final Type type;

    protected TypeToken() {
        Type superclass = getClass().getGenericSuperclass();
        if (!(superclass instanceof ParameterizedType pt)) {
            throw new IllegalStateException("Missing type parameter");
        }
        this.type = pt.getActualTypeArguments()[0];
    }

    public Type type() {
        return type;
    }
}
```

Usage:

```java
var token = new TypeToken<List<String>>() {};
System.out.println(token.type()); // java.util.List<java.lang.String>
```

Why does this work despite erasure? Erasure removes type arguments from **instances**, not from **class definitions**. Writing `new TypeToken<List<String>>() {}` creates an anonymous subclass whose superclass in the classfile `Signature` attribute is permanently recorded as `TypeToken<List<String>>`. `getGenericSuperclass()` reads that metadata back at runtime.

```java
    TypeToken<List<Integer>> token =
        new TypeToken<List<Integer>>() {};
    // Transforms to
    // public class TypeToken_List_Integer extends TypeToken<List<Integer>> {
    //     public TypeToken_List_Integer() { super();}
    //  }
```
---

# Exercises

Work through these in `core/generics/`. Compile and run from `core/generics/` using `javac`, `java`, and `javap`.

## Exercise 1: Recursive bounds and `? super T`

Create `BoundsLab.java`:

1. Write `static <T extends Comparable<T>> T maxStrict(List<T> items)` that returns the maximum element.
2. Try calling `maxStrict(List.of(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 12, 4)))` and read the exact compiler error (`LocalDate` implements `Comparable<ChronoLocalDate>`, not `Comparable<LocalDate>`).
3. Write a fixed version `static <T extends Comparable<? super T>> T maxFlexible(List<? extends T> items)` and verify it works with `List<LocalDate>` and `List<String>`.
4. Build a 2-level fluent builder (`abstract class BaseBuilder<B extends BaseBuilder<B>>` with `B name(String n)` and `protected abstract B self()`, extended by `final class UserBuilder extends BaseBuilder<UserBuilder>` with `UserBuilder age(int a)`). Verify `new UserBuilder().name("ada").age(36)` compiles without any cast.

**Done when:** you have seen `maxStrict` reject `List<LocalDate>`, fixed it with `? super T`, and chained base and subclass builder methods cleanly.

## Exercise 2: Covariance vs invariance, PECS, and wildcard capture

Create `WildcardLab.java`:

1. Trigger `ArrayStoreException` in 3 lines by assigning `Integer[]` to `Number[]` and storing a `Double`.
2. Write `static <T> void copyAll(List<? super T> dest, List<? extends T> src)` that appends every item from `src` into `dest`. Call it to copy:
   - `List<Integer>` into `List<Number>`
   - `List<Integer>` into `List<Object>`
   - `List<String>` into `List<CharSequence>`
3. Write `static void swap(List<?> list, int i, int j)`:
   - First try `list.set(i, list.set(j, list.get(i)));` directly inside `swap` and read the wildcard capture error from `javac`.
   - Fix it with a `private static <T> void swapHelper(List<T> list, int i, int j)`.
4. Test `swap` on a mutable `ArrayList<String>` and print before and after.

**Done when:** you have observed `ArrayStoreException`, copied across subtype/supertype lists using PECS, and fixed `swap` with wildcard capture.

## Exercise 3: Type erasure and bridge methods with `javap`

Create `BridgeLab.java`:

1. Define `static class Box<T>` with a `private T value`, `public void set(T value)`, and `public T get()`.
2. Define `static class StringBox extends Box<String>` overriding `public void set(String value)` to call `super.set(value.trim())`.
3. Compile `BridgeLab.java` and inspect the generated bytecode for `StringBox`:

```powershell
javac BridgeLab.java
javap -p -c 'BridgeLab$StringBox'
```

4. Find both `set(java.lang.String)` and the synthetic bridge method `set(java.lang.Object)` in the `javap` output, including the `checkcast java/lang/String` instruction inside `set(java.lang.Object)`. (Run `javap -p -v 'BridgeLab$StringBox'` if you also want to see the `ACC_BRIDGE` and `ACC_SYNTHETIC` flags.)
5. In `main`, create a `StringBox`, assign it to a raw `Box raw = box;`, and call `raw.set(123);`. Run it and confirm the bridge method throws `ClassCastException` on that line.

**Done when:** you have inspected the generated `set(Object)` bridge method and `checkcast` in `javap`, and watched it fail with `ClassCastException` through a raw reference.

## Exercise 4: Heap pollution and `@SafeVarargs`

Create `VarargsLab.java`:

1. Write `static void pollute(List<String>... lists)`:
   - Assign `Object[] arr = lists;`
   - Store `arr[0] = List.of(42);`
   - Read `String first = lists[0].getFirst();` and print it.
   - Call `pollute(List.of("ok"))` from `main` inside a `try / catch (ClassCastException e)` block and print the exception. Notice the crash happens on `getFirst()`, not on `arr[0] = List.of(42)`.
2. Write a genuinely safe `@SafeVarargs static <T> List<T> concat(List<? extends T>... lists)` that copies all elements into a new `ArrayList<T>` without mutating or leaking `lists`. Call it with `List.of(1, 2)` and `List.of(3.5)` assigned to `List<Number>`.
3. Briefly try putting `@SafeVarargs` on a non-final instance method `public <T> void bad(T... items) {}` and confirm `javac` rejects it.

**Done when:** you have reproduced varargs heap pollution, written a clean `@SafeVarargs` method, and verified the non-overridable compiler rule.

## Exercise 5: Type tokens and super type tokens

Create `TypeTokenLab.java`:

1. Build `TypedRegistry` using `Map<Class<?>, Object>` with `<T> void put(Class<T> type, T value)` and `<T> T get(Class<T> type)` backed by `type.cast(...)`. Store a `String`, an `Integer`, and a `LocalDate`, and retrieve each without casts at the call site.
2. Implement `abstract static class TypeToken<T>` using `getClass().getGenericSuperclass()` and `ParameterizedType`.
3. Create tokens for:
   - `new TypeToken<List<String>>() {}`
   - `new TypeToken<Map<String, List<Integer>>>() {}`
   Print each token's `type()` and verify the full nested generic types survive at runtime.
4. Also test `new TypeToken() {}` (raw anonymous subclass) and confirm your constructor throws `IllegalStateException`.

**Done when:** `TypedRegistry` returns strongly typed values with zero unchecked warnings, and `TypeToken` prints full parameterized types at runtime.
