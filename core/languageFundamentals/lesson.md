# Language fundamentals: modern Java and gotchas

All examples target **Java 25 LTS** and compile without preview flags.

## Table of contents

- [1. Type conversions, numeric promotion, and narrowing traps](#1-type-conversions-numeric-promotion-and-narrowing-traps)
- [2. Strings, immutability, string pool, and interning](#2-strings-immutability-string-pool-and-interning)
- [3. `StringBuilder` and `StringBuffer`](#3-stringbuilder-and-stringbuffer)
- [4. Wrapper classes, autoboxing, and unboxing traps](#4-wrapper-classes-autoboxing-and-unboxing-traps)
- [5. Varargs](#5-varargs)
- [6. Enums](#6-enums)
- [7. Switch expressions](#7-switch-expressions)
- [8. Pattern matching](#8-pattern-matching)
- [Exercises](#exercises)

## 1. Type conversions, numeric promotion, and narrowing traps

Java performs widening conversions automatically (`byte -> short -> int -> long -> float -> double`, and `char -> int`). Narrowing requires an explicit cast and silently truncates bits if the value does not fit.

### Binary numeric promotion

Arithmetic operators (`+`, `-`, `*`, `/`, `%`) promote operands smaller than `int` to `int` before computing the result. That is why this fails to compile:

```java
byte a = 10;
byte b = 20;
byte c = a + b; // compile error: int cannot be converted to byte
```

Both `a` and `b` widen to `int`, so `a + b` has type `int`. You must cast the result: `byte c = (byte) (a + b);`.

### Compound assignment hides a cast

Compound assignment operators (`+=`, `-=`, `*=`, `/=`) insert an implicit narrowing cast:

```java
byte b = 120;
b += 20; // compiles! Equivalent to: b = (byte) (b + 20)
System.out.println(b); // -116 (silent overflow)
```

`b = b + 20` fails at compile time, while `b += 20` compiles and wraps around. The same applies to `int += long` and `int += double`.

### Integer overflow and `Math.addExact`

Integer arithmetic in Java wraps silently using two's complement:

```java
int max = Integer.MAX_VALUE;
System.out.println(max + 1); // -2147483648
```

When overflow is a bug rather than desired wraparound, use `Math.addExact`, `Math.multiplyExact`, or `Math.toIntExact`. They throw `ArithmeticException` instead of silently wrapping.

### Widening to floating point loses precision

`int` to `float` and `long` to `double` are widening conversions, so the compiler allows them without a cast. They can still lose precision because `float` only has 24 bits of significand and `double` only has 53 bits:

```java
int n = 123_456_789;
float f = n;
System.out.println(n - (int) f); // -3
```

Never use `float` or `double` for money or exact decimal arithmetic. Use `BigDecimal` constructed from a `String` (`new BigDecimal("0.1")`), not from a `double` (`new BigDecimal(0.1)` captures the binary floating-point approximation).

## 2. Strings, immutability, string pool, and interning

`String` is `final` and immutable. Its backing `byte[]` (using compact strings: Latin-1 when possible, UTF-16 otherwise) cannot be modified after construction. Immutability makes strings safe to share across threads, safe to use as `HashMap` keys, and eligible for pooling.

### The string pool

String literals live in the string pool on the heap. Two identical literals in the same JVM refer to the exact same `String` object:

```java
String a = "java";
String b = "java";
String c = new String("java");

System.out.println(a == b);      // true (same pooled instance)
System.out.println(a == c);      // false (explicit new object on heap)
System.out.println(a.equals(c)); // true (same characters)
```

Compile-time constant expressions are folded by `javac` and placed in the pool:

```java
String d = "ja" + "va";
System.out.println(a == d); // true (folded at compile time)

String prefix = "ja";
String e = prefix + "va";
System.out.println(a == e); // false (computed at runtime)
```

If `prefix` is declared `final String prefix = "ja";`, it becomes a constant variable and `prefix + "va"` is folded at compile time again, so `a == e` becomes `true`.

### `String.intern()`

Calling `s.intern()` checks the string pool. If an equal string is already pooled, it returns the pooled reference. Otherwise it adds `s` to the pool and returns `s`.

```java
String c = new String("java");
System.out.println(a == c.intern()); // true
```

In practice, avoid calling `intern()` unless you have profiled a real memory bottleneck with millions of duplicate strings. Overusing it bloats the string table and slows down lookups. Always compare string contents with `.equals()`, never `==`.

### Text blocks

For multi-line strings (SQL, JSON, HTML), use text blocks (`"""`):

```java
String json = """
        {
            "name": "Alice",
            "role": "developer"
        }
        """;
```

The closing `"""` position controls incidental indentation stripping. Move the closing delimiter left to keep leading spaces, or align it with the content to strip them.

## 3. `StringBuilder` and `StringBuffer`

Because `String` is immutable, concatenating strings inside a loop with `+` allocates a new `String` on every iteration and copies the accumulated characters each time, turning an O(n) task into O(n^2):

```java
// Avoid this in a loop
String out = "";
for (int i = 0; i < 10_000; i++) {
    out += i;
}

// Use StringBuilder instead
StringBuilder sb = new StringBuilder();
for (int i = 0; i < 10_000; i++) {
    sb.append(i);
}
String result = sb.toString();
```

Outside of loops, a single expression like `"Hello, " + name + "!"` is already optimized by `javac` using `invokedynamic` (`StringConcatFactory`). You do not need to replace simple one-line `+` concatenations with `StringBuilder`.

`StringBuffer` has the same API as `StringBuilder`, except every method is `synchronized`. It exists for legacy thread safety. Almost no code needs a single mutable string builder shared across threads, so default to `StringBuilder`.

## 4. Wrapper classes, autoboxing, and unboxing traps

Every primitive has a wrapper class (`int` -> `Integer`, `double` -> `Double`, `boolean` -> `Boolean`, etc.) needed for generics and collections. The compiler automatically converts between them:

- Autoboxing calls `Integer.valueOf(x)`.
- Unboxing calls `x.intValue()`.

Three traps come up regularly.

### 1. The `Integer` cache trap (`==` works until 128)

`Integer.valueOf` caches values from `-128` to `127` (required by the Java specification; `Byte`, `Short`, `Long`, and `Character` have similar caches):

```java
Integer a = 127;
Integer b = 127;
System.out.println(a == b); // true (cached instance)

Integer c = 128;
Integer d = 128;
System.out.println(c == d); // false (two distinct objects)
```

Always compare wrappers with `.equals()` or `Objects.equals(a, b)`.

### 2. `NullPointerException` on unboxing

Unboxing a `null` wrapper throws `NullPointerException` because the compiler emits `x.intValue()`:

```java
Integer count = null;
int n = count; // NullPointerException
```

A subtler version happens with the ternary operator. If one branch is a primitive and the other is a wrapper, Java unboxes the wrapper:

```java
boolean flag = false;
Integer fallback = null;
Integer result = flag ? 1 : fallback; // NullPointerException!
```

Even though `result` is `Integer`, `1` is a primitive `int`, so the ternary expression evaluates to `int`, unboxes `fallback`, and crashes before boxing back to `Integer`.

### 3. Hidden allocations in hot loops

```java
Long sum = 0L; // should be primitive long
for (long i = 0; i < 10_000_000; i++) {
    sum += i; // unboxes sum, adds i, allocates a new Long every iteration
}
```

That single capital `L` allocates ten million `Long` objects. Use primitives for local accumulators and math.

## 5. Varargs

A varargs parameter (`T... args`) is compiled as an array (`T[] args`). Callers can pass zero arguments, multiple arguments, or an existing array.

Rules and gotchas:

- Only one varargs parameter is allowed per method, and it must be the last parameter.
- Calling a varargs method allocates a new array on every call (unless the caller already passed an array).
- Passing `null` is ambiguous if overloaded, and passes a `null` array reference rather than a 1-element array containing `null`. Cast it explicitly: `(Object) null` vs `(Object[]) null`.
- Overload resolution picks exact matches first, then widening, then boxing, and varargs last. Combining overloading with varargs easily creates confusing or ambiguous calls.

```java
static int sum(int first, int... rest) {
    int total = first;
    for (int n : rest) {
        total += n;
    }
    return total;
}
```

Requiring at least one leading parameter (`int first, int... rest`) is a clean pattern when zero arguments should be a compile-time error instead of a runtime check.

## 6. Enums

Java enums are full classes that implicitly extend `java.lang.Enum`. Each constant is a `public static final` singleton instance created once when the enum class initializes.

Enums can hold fields, constructors (always `private`), regular methods, and even per-constant abstract method implementations:

```java
public enum Operation {
    ADD("+") {
        @Override
        public double apply(double a, double b) {
            return a + b;
        }
    },
    SUBTRACT("-") {
        @Override
        public double apply(double a, double b) {
            return a - b;
        }
    },
    MULTIPLY("*") {
        @Override
        public double apply(double a, double b) {
            return a * b;
        }
    },
    DIVIDE("/") {
        @Override
        public double apply(double a, double b) {
            if (b == 0) {
                throw new ArithmeticException("Division by zero");
            }
            return a / b;
        }
    };

    private final String symbol;

    Operation(String symbol) {
        this.symbol = symbol;
    }

    public String symbol() {
        return symbol;
    }

    public abstract double apply(double a, double b);
}
```

Practical details:

- Compare enum constants with `==`. It is null-safe and faster than `.equals()`.
- Never persist `ordinal()` to a database or wire format. Reordering or inserting a constant silently corrupts existing data. Store an explicit field or `name()` instead.
- `EnumSet` and `EnumMap` are specialized collections backed by bit vectors and arrays. Prefer them over `HashSet` and `HashMap` whenever the element or key type is an enum.

## 7. Switch expressions

Traditional `switch` statements suffer from silent fall-through when you forget `break`, awkward scoping across cases, and no exhaustiveness checking. Switch expressions fix all three.

```java
int days = switch (month) {
    case JAN, MAR, MAY, JUL, AUG, OCT, DEC -> 31;
    case APR, JUN, SEP, NOV -> 30;
    case FEB -> isLeapYear ? 29 : 28;
};
```

Key rules:

- **Arrow labels (`->`) never fall through.** Multiple constants go in one comma-separated label.
- **Exhaustiveness is enforced by the compiler.** If you switch on an enum and cover every constant, you do not need a `default` branch. Even better, if someone later adds a new enum constant, the compiler flags every switch expression that forgot to handle it.
- **Multi-statement blocks use `yield`** to return a value from a branch:

```java
String label = switch (statusCode) {
    case 200, 201 -> "OK";
    case 400, 404 -> "Client error";
    case 500 -> {
        logError(statusCode);
        yield "Server error";
    }
    default -> "Unknown: " + statusCode;
};
```

Do not mix arrow (`->`) and colon (`:`) cases in the same `switch`.

## 8. Pattern matching

Pattern matching combines a type check, a cast, and a variable binding into one step.

### Pattern matching for `instanceof`

Instead of checking and casting manually:

```java
if (obj instanceof String s && !s.isBlank()) {
    System.out.println(s.toUpperCase());
}
```

The pattern variable `s` is in scope wherever the compiler can prove the pattern matched. That includes the right-hand side of `&&` and even after an early return:

```java
if (!(obj instanceof String s)) {
    return;
}
// s is in scope here
System.out.println(s.length());
```

### Pattern matching for `switch`

`switch` accepts reference types, type patterns, `null`, and guarded patterns with `when`:

```java
static String describe(Object obj) {
    return switch (obj) {
        case null -> "null";
        case String s when s.isBlank() -> "blank string";
        case String s -> "string of length " + s.length();
        case Integer i when i < 0 -> "negative int: " + i;
        case Integer i -> "non-negative int: " + i;
        case int[] arr -> "int array of length " + arr.length;
        default -> "other: " + obj.getClass().getSimpleName();
    };
}
```

Rules the compiler enforces:

- **Dominance**: a more specific or guarded case must come before a general case. Putting `case String s` before `case String s when s.isBlank()` is a compile error.
- **Null handling**: if `case null` is absent, switching on `null` throws `NullPointerException` (preserving legacy behavior). You can combine null with default: `case null, default -> ...`.
- **Exhaustiveness**: switching on an open type like `Object` requires `default`. When you combine pattern `switch` with `sealed` interfaces and `record` types in chapter 3, the compiler checks exhaustiveness without needing `default`.

### Unnamed patterns and variables (`_`)

When syntax requires a variable or pattern binding that you do not use, replace the name with `_`:

```java
static String kind(Object obj) {
    return switch (obj) {
        case String _ -> "text";
        case Number _ -> "number";
        default -> "other";
    };
}
```

This also works in `catch (NumberFormatException _)` and unused lambda parameters.

---

# Exercises

Work through these in `core/languageFundamentals/`. Compile and run from the terminal with `javac` and `java`. Use `javap -c` where asked so you see what the compiler actually emits.

## Exercise 1: Numeric promotion and overflow traps

Create a class `NumericTraps` with a `main` method that demonstrates and explains (via printed output or short comments):

1. Adding two `byte` values and comparing `b = b + 20` vs `b += 20` when starting from `120`.
2. Wrapping `Integer.MAX_VALUE + 1` vs catching `ArithmeticException` from `Math.addExact(Integer.MAX_VALUE, 1)`.
3. Precision loss when converting `int` (`123_456_789`) to `float` and back.
4. Comparing `0.1 + 0.2 == 0.3` with `double`, `new BigDecimal(0.1)`, and `new BigDecimal("0.1")`.

**Done when:** you can explain why `b += 20` compiles without a cast and why `new BigDecimal(0.1)` is a bug.

## Exercise 2: String pool, concatenation, and bytecode inspection

Create a class `StringLab` that:

1. Tests `==` and `.equals()` across:
   - two identical string literals
   - a compile-time concatenation (`"ja" + "va"`)
   - a runtime concatenation using a non-final local variable
   - a compile-time concatenation using a `final` local variable
   - `new String("java")` and its `.intern()` result
2. Benchmarks building a 50,000-character string with `+` in a loop vs `StringBuilder` using `System.nanoTime()`.
3. Inspect the compiled class with `javap -c StringLab` and find the difference between a single-line `"a" + b + "c"` concatenation and the loop concatenation.

**Done when:** you have measured the timing gap and seen the generated bytecode for both concatenations.

## Exercise 3: Autoboxing traps

Create a class `BoxingLab` that reproduces and fixes all three traps:

1. Compare two `Integer` values at `127` and `128` using `==` and `.equals()`.
2. Trigger a `NullPointerException` using a ternary expression with a primitive branch and a `null` `Integer` branch, catch it, and write the fixed version.
3. Measure the time difference between summing `1` to `50_000_000` into a `Long` vs a primitive `long`. Run `javap -c BoxingLab` on the method to see the `Long.valueOf` and `Long.longValue` calls inside the loop.

**Done when:** you can spot hidden boxing allocations in code and bytecode.

## Exercise 4: Rich enum calculator with varargs

Create an enum `Operation` with `ADD`, `SUBTRACT`, `MULTIPLY`, and `DIVIDE`, each carrying its symbol (`+`, `-`, `*`, `/`) and implementing `abstract double apply(double a, double b)`.

Add:

1. A static lookup method `Operation fromSymbol(String symbol)` implemented with a `switch` expression that throws `IllegalArgumentException` for unknown symbols.
2. A method `double applyAll(double first, double... rest)` that folds `apply` left-to-right across all arguments (for example, `Operation.SUBTRACT.applyAll(10, 3, 2)` returns `5.0`).
3. A small `main` program that takes command-line arguments like `java Operation + 10 20 5` and prints the result.

**Done when:** `applyAll` refuses zero numbers at compile time, `fromSymbol` uses a switch expression, and division by zero fails cleanly.

## Exercise 5: Pattern matching command parser

Create a class `ValueFormatter` with a method `static String format(Object input)` using pattern matching in `switch` (with `when` guards, `null` handling, and `_` where a binding is unused):

- `null` -> `"<null>"`
- Blank `String` -> `"<blank>"`
- Non-blank `String` -> `"str(" + s.length() + "): " + s.trim()`
- Negative `Integer` -> `"neg: " + i`
- Non-negative `Integer` -> `"int: " + i`
- `Double` that is `NaN` or infinite -> `"non-finite double"`
- Finite `Double` -> formatted to 2 decimal places (`String.format("%.2f", d)`)
- `int[]` -> `"int[" + arr.length + "]"`
- Any other `Object` -> `"other(" + obj.getClass().getSimpleName() + ")"`

Test every branch in `main`, including verifying that putting an unguarded `case String s` before the guarded `case String s when s.isBlank()` fails to compile.

**Done when:** every branch runs without `instanceof` casts and you have seen the compiler reject a dominated case.
