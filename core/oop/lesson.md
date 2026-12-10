# Object-oriented programming: modern Java and deep dive

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Static vs instance initialization order](#1-static-vs-instance-initialization-order)
- [2. Access modifiers and package-private design](#2-access-modifiers-and-package-private-design)
- [3. Default, static, and private interface methods](#3-default-static-and-private-interface-methods)
- [4. Composition vs inheritance](#4-composition-vs-inheritance)
- [5. Object lifecycle](#5-object-lifecycle)
- [6. `Object` class contract (`equals`, `hashCode`, `toString`)](#6-object-class-contract-equals-hashcode-tostring)
- [7. Records](#7-records)
- [8. Sealed classes and interfaces](#8-sealed-classes-and-interfaces)
- [9. Nested, inner, local, and anonymous classes](#9-nested-inner-local-and-anonymous-classes)
- [Exercises](#exercises)

## 1. Static vs instance initialization order

When the JVM loads a class hierarchy and creates an instance, it runs initialization code in a strict order:

1. Superclass `static` fields and `static { ... }` blocks, in textual order (once per class load).
2. Subclass `static` fields and `static { ... }` blocks, in textual order (once per class load).
3. Superclass instance fields and `{ ... }` instance initializer blocks, in textual order.
4. Superclass constructor body.
5. Subclass instance fields and `{ ... }` instance initializer blocks, in textual order.
6. Subclass constructor body.

Static initialization happens lazily on first active use of the class, such as instantiating it, calling a static method, or reading a non-constant static field. A `static final` compile-time constant primitive or `String` literal gets inlined by `javac` and does not trigger class initialization.

### The overridable method in constructor trap

Never call an overridable method from a constructor. Because the superclass constructor runs before the subclass initializes its fields, the overridden method sees uninitialized default values (`0`, `false`, `null`):

```java
class Base {
    Base() {
        logState(); // dynamic dispatch hits Sub.logState() before Sub's fields exist
    }

    void logState() {
        System.out.println("Base");
    }
}

class Sub extends Base {
    private final String name = "ready";

    @Override
    void logState() {
        System.out.println("Sub name = " + name); // prints "Sub name = null"
    }
}
```

In a constructor, only call `private`, `final`, or `static` methods.

### Flexible constructor bodies in Java 25

Before Java 25, `super(...)` or `this(...)` had to be the very first statement in a constructor. That forced awkward static helper methods just to validate arguments before calling `super(...)`.

Java 25 (JEP 513) allows prologue statements before `super(...)` or `this(...)`, as long as they do not read `this`:

```java
class PositiveRange extends Range {
    PositiveRange(int start, int end) {
        if (start <= 0 || end < start) {
            throw new IllegalArgumentException("Invalid positive range: " + start + ".." + end);
        }
        super(start, end);
    }
}
```

If validation fails, the constructor throws before the superclass allocates or initializes anything.

## 2. Access modifiers and package-private design

Java has four visibility levels:

| Modifier | Same class | Same package | Subclass in other package | Everywhere |
| --- | --- | --- | --- | --- |
| `private` | Yes | No | No | No |
| (none / package-private) | Yes | Yes | No | No |
| `protected` | Yes | Yes | Yes (with a catch) | No |
| `public` | Yes | Yes | Yes | Yes |

### The `protected` edge case

A subclass in another package can access a `protected` member inherited on `this` or on an instance of its own subclass type. It cannot access that `protected` member on a plain superclass reference:

```java
// package a
public class Parent {
    protected int secret = 42;
}

// package b
public class Child extends Parent {
    void inspect(Parent otherParent, Child otherChild) {
        int x = this.secret;       // compiles
        int y = otherChild.secret; // compiles
        int z = otherParent.secret; // compile error
    }
}
```

Also note that `protected` grants access to every class in the same package, even unrelated ones. It is wider than package-private, not narrower.

### Package-private as an encapsulation tool

Most Java code overuses `public`. If a class is an implementation detail, omit `public` so it stays package-private. Expose only a small `public` interface and a `public` factory method (or `static` method on the interface). Callers outside the package can use the behavior without coupling to concrete classes, and you can refactor or replace the implementations freely.

## 3. Default, static, and private interface methods

Interfaces are no longer just lists of abstract methods:

- `default` methods provide a body so you can add new operations to an existing interface without breaking every implementer.
- `static` methods hold factories or helpers tied to the interface type (like `List.of(...)` or `Comparator.comparing(...)`). Implementers do not inherit them; call them on the interface name itself.
- `private` methods (instance or `static`) let you share helper logic between multiple `default` or `static` methods without exposing that helper as part of the public contract.

```java
public interface Notifier {
    void sendRaw(String payload);

    default void sendAlert(String message) {
        sendRaw(format("ALERT", message));
    }

    default void sendInfo(String message) {
        sendRaw(format("INFO", message));
    }

    private String format(String level, String message) {
        return "[" + level + "] " + message.strip();
    }

    static Notifier console() {
        return System.out::println;
    }
}
```

### Diamond conflict resolution

If a class implements two interfaces that define the same `default` method signature, the compiler rejects the ambiguity. You must override the method and either provide new logic or delegate explicitly with `InterfaceName.super.method()`:

```java
interface Auditable {
    default String tag() { return "audit"; }
}

interface Cacheable {
    default String tag() { return "cache"; }
}

class RecordStore implements Auditable, Cacheable {
    @Override
    public String tag() {
        return Auditable.super.tag() + "+" + Cacheable.super.tag();
    }
}
```

One extra rule: a class method always wins over an interface `default` method. If a superclass defines `tag()`, that overrides any interface `default` method.

## 4. Composition vs inheritance

Implementation inheritance (`extends`) couples a subclass to the internal details of its superclass. That creates the fragile base class problem.

A classic example from Effective Java is subclassing `HashSet` to count insertions:

```java
class BrokenCountingSet<E> extends HashSet<E> {
    private int addedCount = 0;

    @Override
    public boolean add(E e) {
        addedCount++;
        return super.add(e);
    }

    @Override
    public boolean addAll(Collection<? extends E> c) {
        addedCount += c.size();
        return super.addAll(c);
    }

    public int addedCount() {
        return addedCount;
    }
}
```

Calling `addAll(List.of("a", "b", "c"))` sets `addedCount` to `6`, not `3`. Internally, `AbstractCollection.addAll` calls `this.add(...)` for each element, so every item is counted twice. Even if you remove the `addAll` override, your subclass now depends on an undocumented implementation detail of `HashSet`.

### Fix with composition and forwarding

Hold a `Set<E>` as a `private final` field and implement `Set<E>` (or expose only the methods you need) by delegating to the wrapped instance:

```java
class CountingSet<E> {
    private final Set<E> delegate;
    private int addedCount = 0;

    CountingSet(Set<E> delegate) {
        this.delegate = Objects.requireNonNull(delegate);
    }

    public boolean add(E e) {
        addedCount++;
        return delegate.add(e);
    }

    public boolean addAll(Collection<? extends E> c) {
        addedCount += c.size();
        return delegate.addAll(c);
    }

    public int addedCount() {
        return addedCount;
    }
}
```

Composition lets you wrap any `Set` (`HashSet`, `TreeSet`, `LinkedHashSet`), keeps you insulated from superclass internals, and lets you swap implementations at runtime. Reserve inheritance for genuine "is-a" hierarchies that you own and design for extension, or for closed `sealed` hierarchies.

## 5. Object lifecycle

An object moves through four stages:

1. **Allocation and initialization.** `new` allocates memory on the heap, zeroes all fields, runs initializers, and runs the constructor chain.
2. **Reachable.** At least one GC root (stack variable, static field, active thread) can reach the object through a chain of references.
3. **Unreachable.** No GC root can reach it. The object is eligible for garbage collection, though the JVM makes no guarantee about when collection runs.
4. **Reclaimed.** The garbage collector frees the memory.

### Avoid `finalize()`

`Object.finalize()` is deprecated for removal. It runs unpredictably on a separate finalizer thread, can resurrect dead objects, swallows exceptions, and slows down allocation and GC.

For external resources like files, sockets, or database connections, implement `AutoCloseable` and release them deterministically with `try-with-resources` (covered in chapter 4). If you need a last-resort safety net for native memory or off-heap resources, `java.lang.ref.Cleaner` exists, though application code rarely needs it.

## 6. `Object` class contract (`equals`, `hashCode`, `toString`)

`Object.equals` defaults to reference identity (`this == obj`). Value types must override `equals` and `hashCode` together.

### The `equals` contract

Every `equals` implementation must be:

1. **Reflexive:** `x.equals(x)` is `true`.
2. **Symmetric:** `x.equals(y)` matches `y.equals(x)`.
3. **Transitive:** if `x.equals(y)` and `y.equals(z)`, then `x.equals(z)`.
4. **Consistent:** repeated calls return the same result while fields stay unchanged.
5. **Non-null:** `x.equals(null)` returns `false`.

### The `hashCode` contract

- If `a.equals(b)` is `true`, then `a.hashCode() == b.hashCode()` must be `true`.
- Equal hash codes do not require `equals` to be `true` (hash collisions are legal, just slower).

If you override `equals` without overriding `hashCode`, two equal objects get different identity hash codes. `HashMap` and `HashSet` put them in different buckets and fail to find them.

### Mutating a key inside a `HashMap`

```java
var map = new HashMap<MutableKey, String>();
var key = new MutableKey("v1");
map.put(key, "payload");

key.setId("v2"); // changes hashCode after insertion
map.get(key);    // returns null: looks in the bucket for "v2", entry is stuck in "v1"
```

Use immutable fields for `equals` and `hashCode`, or prefer `record` types as map keys.

### `instanceof` vs `getClass()` in `equals`

- `if (!(obj instanceof Point other))` preserves Liskov substitutability for subclasses that do not add value-defining fields, and works with Hibernate/framework proxies.
- `if (obj == null || getClass() != obj.getClass())` enforces exact class equality, which prevents symmetry bugs if a subclass adds fields, but breaks equality between a class and a proxy subclass.

When a class is `final` (including all `record`s), both checks behave identically. Always override `toString()` as well so logs and debugger views show actual state instead of `com.app.Money@4a574795`.

## 7. Records

A `record` is a shallowly immutable data carrier. Writing one line:

```java
public record Money(long cents, String currency) {}
```

makes the compiler generate:

- A `final` class extending `java.lang.Record`.
- `private final` fields `cents` and `currency`.
- A canonical constructor `Money(long cents, String currency)`.
- Component accessors `cents()` and `currency()` (no `get` prefix).
- Value-based `equals`, `hashCode`, and `toString` covering every component.

### Compact constructors and defensive copying

Use a compact constructor to validate invariants or normalize inputs without repeating field assignments:

```java
public record Order(String id, List<String> items) {
    public Order {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        items = List.copyOf(items); // defensive immutable copy
    }
}
```

The compiler appends `this.id = id; this.items = items;` at the end of the compact constructor. Because records are only shallowly immutable, calling `List.copyOf(items)` prevents callers from mutating the list they passed in.

### Record restrictions

- Records are implicitly `final` and cannot extend another class. They can implement interfaces.
- You cannot declare extra instance fields inside the record body. Static fields, static methods, and instance methods are allowed.

### Record patterns

You can deconstruct records directly inside `instanceof` and `switch`:

```java
record Point(int x, int y) {}
record Line(Point start, Point end) {}

static boolean isHorizontal(Object obj) {
    return obj instanceof Line(Point(_, int y1), Point(_, int y2)) && y1 == y2;
}
```

Notice `_` from chapter 2 skipping the unused `x` components.

## 8. Sealed classes and interfaces

Before Java 17, inheritance in Java was all or nothing. A class was either `final` (nobody can extend it) or open (anyone anywhere can extend it). Interfaces were always open. There was no clean way to say: "This type has a fixed set of subtypes, and no others exist."

A `sealed` class or interface solves that problem. It lets you declare the exact, closed list of types allowed to extend or implement it.

### Why you would want a closed hierarchy

Think about the result of charging a credit card. There are three possible outcomes, and each one carries different data:

- Approved: has a `txId` and an amount in `cents`.
- Declined: has a `reason`, and no transaction ID.
- Pending: has a `txId`, and no final amount or decline reason yet.

Without sealed interfaces, Java developers usually reach for one of two awkward workarounds:

1. **A single class with nullable fields.** You create one `PaymentResult` class with `status`, `txId`, `cents`, and `reason`. Now every caller has to remember which fields are `null` for which status, and nothing stops someone from constructing a `DECLINED` result that also has `cents = 5000`.
2. **An `enum`.** Enums give you a fixed set of cases (`APPROVED`, `DECLINED`, `PENDING`), and `switch` checks exhaustiveness on them. The problem is that each enum constant is a single fixed instance. You cannot create two `APPROVED` instances with different `txId` values.

A `sealed interface` paired with `record`s is the middle ground: an enum where each case is its own type with its own fields. Impossible states cannot be constructed at all.

```java
public sealed interface PaymentResult permits Approved, Declined, Pending {}

public record Approved(String txId, long cents) implements PaymentResult {}
public record Declined(String reason) implements PaymentResult {}
public record Pending(String txId) implements PaymentResult {}
```

Because `Approved`, `Declined`, and `Pending` are separate types, `Declined` does not even have a `txId` field.

### Nested shorthand (no `permits` needed)

If all permitted subtypes live in the same source file as the `sealed` interface, you can omit the `permits` clause and the compiler infers it. Nesting the records inside the interface is common in modern Java because it keeps related variants together under one namespace:

```java
public sealed interface PaymentResult {
    record Approved(String txId, long cents) implements PaymentResult {}
    record Declined(String reason) implements PaymentResult {}
    record Pending(String txId) implements PaymentResult {}
}
```

Callers refer to them as `PaymentResult.Approved`, `PaymentResult.Declined`, and `PaymentResult.Pending`, or import them statically.

### Subtype rules: `final`, `sealed`, and `non-sealed`

Every direct subtype of a `sealed` type must explicitly declare one of three modifiers so the hierarchy cannot be accidentally left open:

- `final`: ends this branch. No further subclassing is allowed. Records are implicitly `final`.
- `sealed`: keeps this branch closed, with its own `permits` list. Useful for grouping related cases:

```java
public sealed interface PaymentResult permits Approved, Failed {}
public record Approved(String txId, long cents) implements PaymentResult {}

public sealed interface Failed extends PaymentResult permits Declined, GatewayTimeout {}
public record Declined(String reason) implements Failed {}
public record GatewayTimeout(int retryAfterSeconds) implements Failed {}
```

Now a caller can match on `Failed` as a group or handle `Declined` and `GatewayTimeout` individually.

- `non-sealed`: deliberately re-opens that one branch so external code can extend it freely, while the other branches stay closed.

Two location rules also apply:

- All permitted subtypes must live in the same package (or the same module if using JPMS).
- The compiler writes the permitted list into the bytecode as a `PermittedSubclasses` attribute, so the JVM rejects unauthorized subclasses at class-load time too, not only at compile time.

### Exhaustive `switch` with no `default`

With a normal `interface PaymentResult`, `javac` has no way to know whether some other JAR defines a fourth implementation. That forces you to write a `default` branch in every `switch`. If you later add a new implementation, existing `switch` statements still compile and silently hit `default` at runtime.

With a `sealed interface`, `javac` knows every possible subtype. You can write a `switch` expression with no `default` branch:

```java
static String summarize(PaymentResult result) {
    return switch (result) {
        case Approved(var txId, var cents) -> "Paid " + cents + " cents (" + txId + ")";
        case Declined(var reason) -> "Declined: " + reason;
        case Pending(var txId) -> "Pending (" + txId + ")";
    };
}
```

If you later add `record Refunded(String txId) implements PaymentResult`, every `switch` over `PaymentResult` fails to compile until you handle `Refunded`. Avoid adding a catch-all `default` branch to a sealed `switch`, because it disables that compile-time check.

### When to use which

- **Normal `interface`**: open for extension. Use for services, repositories, strategies, or plugin points where callers and tests should be able to supply their own implementations.
- **`enum`**: closed set of fixed singleton values with no per-instance data.
- **`sealed interface`**: closed set of data shapes or states where each variant carries different fields, such as API responses, domain events, state machine states, error types, or AST nodes.

## 9. Nested, inner, local, and anonymous classes

Java has four kinds of nested types.

### Static nested classes

Declared `static class Node` inside an outer class. It has no implicit reference to an outer instance and is essentially a top-level class namespaced inside another class. Default to `static` unless the nested class genuinely needs access to the outer instance's fields.

### Non-static inner classes

Declared `class Cursor` without `static`. Every `Cursor` instance holds a hidden synthetic field `this$0` pointing to its enclosing outer instance.

That hidden reference is a frequent source of memory leaks. If a long-lived cache or background thread holds a non-static inner class instance, the entire outer object graph stays reachable and cannot be garbage collected.

### Local classes and effectively final capture

A class declared inside a method can read local variables from that method only if those variables are `final` or effectively final (never reassigned after initialization). The compiler copies captured values into synthetic fields of the local class; allowing reassignment would let the two copies silently drift out of sync.

### Anonymous classes vs lambdas

Since Java 8, lambdas replace anonymous classes for functional interfaces (interfaces with one abstract method). You still need an anonymous class when you must:

- Extend an abstract or concrete class.
- Implement an interface with multiple abstract methods.
- Hold mutable instance state or refer to the anonymous object itself via `this` (inside a lambda, `this` refers to the enclosing class, not the lambda).

---

# Exercises

Work through these in `core/oop/`. Compile and run from the terminal with `javac` and `java`. Use `javap` where asked to inspect what the compiler generates.

## Exercise 1: Initialization order and constructor traps

Create a file `InitLab.java` containing:

1. A `Parent` and `Child` class, each with a `static` field, a `static` initializer block, an instance field, an instance initializer block, and a constructor that prints when it runs. Instantiate `Child` twice and observe which blocks run once vs every time.
2. Reproduce the constructor override trap: `Parent`'s constructor calls an overridable method `describe()` that `Child` overrides to print a `private final String label = "initialized"`. Observe `null` being printed.
3. Add a `BoundedNumber extends NumberBox` class (with a simple `NumberBox(int value)` parent) that uses a Java 25 flexible constructor body to validate `value >= 0` before calling `super(value)`. Verify that passing `-5` throws `IllegalArgumentException` before `NumberBox`'s constructor prints anything.

**Done when:** you can predict every line of output before running `java InitLab` and have verified the pre-`super(...)` check rejects bad input early.

## Exercise 2: Package-private API and interface evolution

Create two packages under `core/oop/src/`: `billing` and `app`.

In `billing`:

1. Create a `public interface PricingPolicy` with:
   - abstract method `long applyCents(long baseCents)`
   - `default` method `String describe(long baseCents)` that calls a `private` helper method to format cents as `"$X.YY"`
   - `static` factory method `PricingPolicy flatDiscount(long discountCents)` returning an instance of a package-private class `FlatDiscountPolicy`
2. Keep `FlatDiscountPolicy` package-private (no `public` modifier).
3. Add two small interfaces `Auditable` and `Traceable` that both declare `default String marker()`, and a class `BillingEvent` that implements both and resolves the diamond conflict using `InterfaceName.super.marker()`.

In `app`:

4. Write `BillingApp` that uses `PricingPolicy.flatDiscount(...)` and confirms that trying to import or instantiate `billing.FlatDiscountPolicy` directly fails to compile.

**Done when:** `BillingApp` compiles and runs against `PricingPolicy` while `FlatDiscountPolicy` stays inaccessible outside `billing`.

## Exercise 3: Composition over inheritance

Create `CompositionLab.java`:

1. Implement `BrokenCountingSet<E> extends HashSet<E>` overriding both `add` and `addAll`, then call `addAll(List.of("a", "b", "c"))` and print the wrong count (`6`).
2. Implement `SafeCountingSet<E>` using composition around a `private final Set<E>` delegate, supporting `add`, `addAll`, `size`, and `addedCount`. Verify that `addAll(List.of("a", "b", "c"))` reports `3` regardless of whether you wrap a `HashSet` or a `TreeSet`.

**Done when:** both implementations run side by side and you can explain why `BrokenCountingSet` double-counted.

## Exercise 4: Breaking and fixing `equals` and `hashCode`

Create `ContractLab.java`:

1. Write a class `BrokenKey` with a `String code` field that overrides `equals` but does not override `hashCode`. Put `new BrokenKey("A1")` into a `HashMap`, then look up `new BrokenKey("A1")` and confirm `get` returns `null`.
2. Write a class `MutableKey` with proper `equals` and `hashCode`, insert it into a `HashMap`, mutate its field, and confirm `map.get(key)` returns `null` even though `map.size()` is `1`.
3. Write an immutable `ProductKey` class (not a `record`) with `String sku` and `int version`, implementing `equals`, `hashCode`, and `toString` cleanly. Verify reflexivity, symmetry, transitivity, `equals(null) == false`, and `HashMap` lookup.

**Done when:** you have seen both failure modes happen live and fixed them in `ProductKey`.

## Exercise 5: Sealed hierarchy with records and pattern matching

Create `ExprLab.java` modeling an arithmetic expression tree:

1. Define `sealed interface Expr permits Lit, Add, Mul, Neg`.
2. Implement `Lit(double value)`, `Add(Expr left, Expr right)`, `Mul(Expr left, Expr right)`, and `Neg(Expr inner)` as `record`s.
3. Add a compact constructor to `Lit` that rejects `Double.isNaN(value)` or `Double.isInfinite(value)` with `IllegalArgumentException`, and compact constructors to `Add`, `Mul`, and `Neg` that reject `null` operands.
4. Write `static double eval(Expr expr)` and `static String format(Expr expr)` using exhaustive `switch` expressions with record deconstruction patterns and no `default` branch.
5. Run `javap -v Expr.class` and locate the `PermittedSubclasses` attribute in the bytecode.

**Done when:** `eval` and `format` work on nested expressions like `-(2 + 3 * 4)`, invalid inputs fail in compact constructors, and you have seen `PermittedSubclasses` in `javap -v`.

## Exercise 6: Inner class bytecode and capture rules

Create `NestedLab.java`:

1. Inside `NestedLab`, declare a `static class StaticNode` and a non-static `class InnerNode`.
2. Compile `NestedLab.java` and run:
   - `javap -p NestedLab$StaticNode`
   - `javap -p NestedLab$InnerNode`
   Locate the synthetic `final NestedLab this$0;` field in `InnerNode` and confirm `StaticNode` does not have one.
3. Inside a method, create a local class that captures a local variable `prefix`. Verify that reassigning `prefix` after the local class declaration causes a compile error.
4. Compare an anonymous class extending an abstract class `Task` (with two abstract methods `name()` and `run()`) against a lambda implementing `Runnable`, noting why the lambda cannot replace the multi-method abstract class.

**Done when:** you have inspected `this$0` in `javap -p` output and observed the effectively final compiler error.
