# Exception handling

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Exception hierarchy](#1-exception-hierarchy)
- [2. Checked vs unchecked exceptions](#2-checked-vs-unchecked-exceptions)
- [3. `try`, `catch`, `finally`](#3-try-catch-finally)
- [4. `throw` vs `throws`](#4-throw-vs-throws)
- [5. Multiple `catch` blocks and multi-catch](#5-multiple-catch-blocks-and-multi-catch)
- [6. Try-with-resources](#6-try-with-resources)
- [7. Suppressed exceptions](#7-suppressed-exceptions)
- [8. Exception propagation and stack trace cost](#8-exception-propagation-and-stack-trace-cost)
- [9. Exception chaining](#9-exception-chaining)
- [10. Custom exceptions](#10-custom-exceptions)
- [Exercises](#exercises)

## 1. Exception hierarchy

Every throwable object in Java inherits from `java.lang.Throwable`, which splits into two branches:

```text
Throwable
├── Error                (unchecked: JVM-level failures like OutOfMemoryError, StackOverflowError)
└── Exception            (checked by default: IOException, SQLException, ParseException)
    └── RuntimeException (unchecked: NullPointerException, IllegalArgumentException, IllegalStateException)
```

- **`Error`**: signals serious JVM or environment failures (`OutOfMemoryError`, `StackOverflowError`, `NoClassDefFoundError`). Application code should almost never catch `Error` or `Throwable`. You cannot reliably recover from a corrupted heap or missing class definition.
- **`Exception` (excluding `RuntimeException`)**: checked exceptions. The compiler forces you to either catch them or declare them in the method's `throws` clause.
- **`RuntimeException`**: unchecked exceptions. The compiler does not require you to catch or declare them.

## 2. Checked vs unchecked exceptions

The compiler treats checked exceptions as part of a method's contract. If a method declares `throws IOException`, every caller must handle it or propagate it upward.

Use this practical rule when deciding between the two:

- **Checked exceptions** fit recoverable conditions caused by the outside world (missing file, network timeout, malformed external payload) where the immediate caller can realistically retry, fall back, or report an actionable error.
- **Unchecked exceptions** fit programming bugs, broken invariants, invalid arguments, or unrecoverable infrastructure failures where callers several layers up cannot meaningfully recover.

### Checked exceptions and lambdas

Standard functional interfaces in `java.util.function` (`Function`, `Consumer`, `Supplier`, `Predicate`) do not declare checked exceptions. Trying to call a method that throws `IOException` inside `stream.map(...)` fails to compile.

In production code, the usual boundary pattern is to wrap the checked exception in an unchecked one (such as `UncheckedIOException` from the JDK, or a domain-specific `RuntimeException`) right at the lambda or repository boundary, preserving the original exception as the cause.

## 3. `try`, `catch`, `finally`

A `finally` block runs whether the `try` block finishes normally, throws an exception that gets caught, throws an uncaught exception, or executes a `return`.

### The `finally` return and throw trap

Never put `return` or an unhandled `throw` inside `finally`. A `return` in `finally` silently discards any value returned by `try` or `catch`, and even worse, it silently swallows any exception thrown by `try` or `catch`:

```java
static int broken() {
    try {
        throw new IllegalStateException("real bug");
    } finally {
        return 42; // swallows IllegalStateException completely!
    }
}
```

Calling `broken()` returns `42` with zero trace of `IllegalStateException`. Throwing a new exception from `finally` does the same thing: it replaces the original exception and hides the root cause.

### When `finally` does not run

`finally` is guaranteed under normal JVM execution, not under process termination. It will not run if:

- The code calls `System.exit(...)` or `Runtime.getRuntime().halt(...)`.
- The JVM crashes or the OS kills the process (`SIGKILL`).
- The thread is a daemon thread and all non-daemon threads exit.
- The `try` block enters an infinite loop or deadlocks.

## 4. `throw` vs `throws`

- `throw` is an executable statement inside a method body that hands a `Throwable` instance to the JVM and starts unwinding the stack.
- `throws` is a declaration on a method or constructor signature listing the checked exceptions that callers must handle.

### Overriding rules for `throws`

When a subclass overrides a superclass method (or implements an interface method), the overriding method cannot widen the checked exception contract:

- It may declare the **same** checked exceptions.
- It may declare **narrower** (subclass) checked exceptions, such as `FileNotFoundException` instead of `IOException`.
- It may declare **no** checked exceptions at all.
- It **cannot** add new or broader checked exceptions (`Exception` instead of `IOException`).
- It may always throw any unchecked (`RuntimeException`) exception regardless of the superclass signature.

This preserves substitutability: code calling through the superclass or interface type only prepared for the parent's declared checked exceptions.

## 5. Multiple `catch` blocks and multi-catch

When a `try` block has multiple `catch` clauses, the JVM checks them top to bottom and enters the first matching one.

### Ordering rule

Subclasses must come before superclasses:

```java
try {
    readConfig(path);
} catch (FileNotFoundException e) {
    // more specific: must come first
} catch (IOException e) {
    // broader: comes after
}
```

Putting `IOException` before `FileNotFoundException` is a compile error because the second block is unreachable.

### Multi-catch (`|`)

When two unrelated exceptions need the exact same handling, combine them in one `catch` block:

```java
try {
    loadAndParse(path);
} catch (IOException | IllegalArgumentException e) {
    logFailure(e);
}
```

Two compiler rules apply to multi-catch:

- The listed types cannot have a parent-child relationship. Writing `catch (FileNotFoundException | IOException e)` is a compile error because `IOException` already covers both.
- The exception parameter `e` is implicitly `final`. You cannot reassign `e = ...` inside the block.

### Unnamed catch variable (`_`)

When you genuinely do not need the exception object (for example, returning a fallback when parsing a number), Java allows `_`:

```java
static int parseOrDefault(String text, int fallback) {
    try {
        return Integer.parseInt(text);
    } catch (NumberFormatException _) {
        return fallback;
    }
}
```

Use `_` only when ignoring the exception details is intentional. Empty `catch (Exception _) {}` blocks that hide real failures are one of the fastest ways to make bugs impossible to debug.

## 6. Try-with-resources

Any resource implementing `AutoCloseable` (streams, readers, JDBC connections, sockets, locks wrapped in helpers) should be managed with `try-with-resources`:

```java
try (var reader = Files.newBufferedReader(inputPath);
     var writer = Files.newBufferedWriter(outputPath)) {
    reader.transferTo(writer);
}
```

Key mechanics:

- **Reverse close order.** Resources close in the opposite order of declaration. Above, `writer.close()` runs first, then `reader.close()`.
- **Closes before `catch` and `finally`.** Any `catch` or `finally` attached to a try-with-resources block runs after all declared resources have already been closed.
- **Effectively final references.** If you already have an open resource variable that is `final` or effectively final, you can pass it directly: `try (reader) { ... }`.
- **`AutoCloseable` vs `Closeable`.** `java.io.Closeable` extends `AutoCloseable`, narrows `close()` to `throws IOException`, and requires `close()` to be idempotent (calling it twice has no effect). `AutoCloseable.close()` declares `throws Exception` and does not strictly guarantee idempotency, though good implementations make it idempotent anyway.

## 7. Suppressed exceptions

Consider what happens when both the `try` body and `resource.close()` throw an exception.

With a manual `try/finally`:

```java
BufferedReader reader = Files.newBufferedReader(path);
try {
    throw new IllegalStateException("parse failed");
} finally {
    reader.close(); // if this throws IOException, IllegalStateException is lost forever
}
```

The `IOException` from `finally` replaces the `IllegalStateException` from `try`. The real failure vanishes.

With `try-with-resources`, the compiler generates bytecode that keeps the primary exception from the `try` block and attaches any exception thrown by `close()` using `primary.addSuppressed(closeEx)`:

```text
java.lang.IllegalStateException: parse failed
    at App.process(App.java:14)
    Suppressed: java.io.IOException: close failed
        at BrokenResource.close(BrokenResource.java:22)
        at App.process(App.java:15)
```

You can inspect attached exceptions programmatically with `e.getSuppressed()`, which returns a `Throwable[]`. If multiple resources fail to close, every `close()` exception gets attached in order so nothing is dropped.

## 8. Exception propagation and stack trace cost

When a method throws an exception and does not catch it, the JVM pops its stack frame and hands the exception to the caller. This repeats up the call stack until either a matching `catch` block handles it or it reaches the top of the thread.

At the top of a thread, the JVM invokes the thread's `UncaughtExceptionHandler` (by default, printing the stack trace to `System.err`). In a single-threaded CLI program, that terminates the program; in a multi-threaded server or thread pool, an uncaught exception kills only that worker thread (or gets captured inside a `Future`), which can silently swallow failures if nobody checks the result.

### Why exceptions are slow for control flow

Creating an exception object calls `Throwable.fillInStackTrace()`, which walks the current thread's call stack and snapshots every frame. That is fine on rare error paths, and expensive inside hot loops.

Never use exceptions for normal control flow, such as probing whether a string is a number in a tight loop or checking whether a key exists. Validate inputs or use methods that return `Optional` or a `sealed` result type when failure is an expected outcome.

## 9. Exception chaining

When a lower layer throws a technical exception (`SQLException`, `IOException`), you often want a higher layer to translate it into a domain exception (`OrderLoadException`) so callers do not couple to JDBC or file I/O.

Always pass the original exception as the `cause`:

```java
try {
    return loadFromDisk(orderId);
} catch (IOException e) {
    throw new OrderLoadException("Failed to load order " + orderId, e);
}
```

Never do this:

```java
catch (IOException e) {
    throw new OrderLoadException("Failed to load order " + orderId + ": " + e.getMessage());
}
```

Copying only `e.getMessage()` destroys the original exception type, its stack trace, and any deeper causes. With chaining, the stack trace prints a full `Caused by:` trail down to the exact failing line, and callers can traverse it via `e.getCause()`.

## 10. Custom exceptions

Before creating a custom exception class, check whether a standard JDK exception already fits:

- `IllegalArgumentException` for invalid caller inputs.
- `IllegalStateException` for calling an operation when the object is in the wrong state.
- `NullPointerException` via `Objects.requireNonNull(...)` for null arguments.
- `UnsupportedOperationException` for unimplemented optional operations.
- `NoSuchElementException` for missing elements.

Create a custom exception when callers need to catch a specific domain failure or inspect structured failure data. Follow three rules:

1. Provide standard constructors taking `(String message)` and `(String message, Throwable cause)` so chaining always works.
2. Store structured context in `final` fields instead of forcing callers to parse error message strings.
3. Extend `RuntimeException` unless callers are genuinely expected to recover at the immediate call site.

```java
public class InsufficientFundsException extends RuntimeException {
    private final String accountId;
    private final long missingCents;

    public InsufficientFundsException(String accountId, long missingCents) {
        super("Account " + accountId + " is short by " + missingCents + " cents");
        this.accountId = accountId;
        this.missingCents = missingCents;
    }

    public InsufficientFundsException(String accountId, long missingCents, Throwable cause) {
        super("Account " + accountId + " is short by " + missingCents + " cents", cause);
        this.accountId = accountId;
        this.missingCents = missingCents;
    }

    public String accountId() { return accountId; }
    public long missingCents() { return missingCents; }
}
```

### Exceptions vs sealed result types

Exceptions are great for unexpected failures that should abort the current flow and bubble up to a top-level handler. When failure is an ordinary, expected outcome of an operation (like payment declined, validation errors, or parsing untrusted input), a `sealed interface` with `record` variants from chapter 3 is often cleaner, faster, and checked at compile time by `switch`.

---

# Exercises

Work through these in `core/exceptions/`. Compile and run from the terminal with `javac` and `java`.

## Exercise 1: The `finally` trap and `throws` overriding

Create `FinallyLab.java`:

1. Write a method `swallowedException()` that throws `IllegalStateException` in `try` and returns `99` in `finally`. Call it from `main` and confirm the exception disappears.
2. Write a method `overwrittenReturn()` that returns `1` in `try` and returns `2` in `finally`, plus a fixed version that avoids `return` in `finally`.
3. Create a base class `ReaderBase` with `void load() throws IOException` and two subclasses:
   - `NarrowReader` overriding `load() throws FileNotFoundException` (compiles).
   - `SilentReader` overriding `load()` with no `throws` clause (compiles).
   - Briefly test declaring `throws Exception` on a subclass override and confirm `javac` rejects it.

**Done when:** you have observed `finally` swallowing an exception and verified the `throws` narrowing rule with `javac`.

## Exercise 2: Multi-catch and catch ordering

Create `MultiCatchLab.java`:

1. Write a method `parsePort(String raw)` that parses an integer and validates `1 <= port <= 65535`, throwing `IllegalArgumentException` if out of range.
2. Catch `NumberFormatException | IllegalArgumentException`? Wait: `NumberFormatException` extends `IllegalArgumentException`! Try writing `catch (NumberFormatException | IllegalArgumentException e)` first and read the exact compiler error.
3. Fix it using separate ordered `catch` blocks (`NumberFormatException` first, then `IllegalArgumentException`), and also write a valid multi-catch combining two unrelated exceptions (for example, `IOException | IllegalStateException`).
4. Inside the valid multi-catch, try reassigning `e = new IOException("other");` and confirm `javac` rejects it because `e` is implicitly `final`.

**Done when:** you have triggered and understood both multi-catch compiler errors.

## Exercise 3: Try-with-resources and suppressed exceptions

Goal: see why manual `try/finally` loses the original exception when `close()` also throws, and how `try-with-resources` keeps both.

Create `SuppressedLab.java` with four parts:

1. **Create a fake resource class.** Define `static class TrackedResource implements AutoCloseable` with a constructor `TrackedResource(String name, boolean failOnUse, boolean failOnClose)`:
   - `void use()` prints `"using " + name`. If `failOnUse` is `true`, throw `new IllegalStateException("use failed: " + name)`.
   - `@Override public void close() throws IOException` prints `"closing " + name`. If `failOnClose` is `true`, throw `new IOException("close failed: " + name)`.

2. **Write the broken manual cleanup method.** Add `static void runManual() throws Exception`:
   - Create `var r = new TrackedResource("manual", true, true);` (both `use()` and `close()` will throw).
   - Inside `try`, call `r.use();`.
   - Inside `finally`, call `r.close();`.

3. **Write the `try-with-resources` method.** Add `static void runTryWithResources() throws Exception`:
   - Open two resources in one `try (...)` header:
     - `var first = new TrackedResource("first", true, true)`
     - `var second = new TrackedResource("second", false, true)`
   - Inside the `try` body, call `first.use();`. (Do not write a `finally` block; Java closes both resources automatically.)

4. **Call both from `main` and compare what gets caught.**
   - Call `runManual()` inside a `try / catch (Exception e)` block. Print `e` and `e.getSuppressed().length`.
   - Call `runTryWithResources()` inside a second `try / catch (Exception e)` block. Print `e`, then loop over `for (Throwable s : e.getSuppressed())` and print each suppressed exception.

**Done when:** your output matches both bullets above and you can trace why `runManual()` dropped the `IllegalStateException`.

## Exercise 4: Exception chaining and custom exceptions

Create `ChainingLab.java`:

1. Define a custom unchecked `InventoryException extends RuntimeException` with a `final String sku` field and both `(String sku, String message)` and `(String sku, String message, Throwable cause)` constructors.
2. Build a 3-method call chain:
   - `readFile(String sku)` throws `new IOException("disk offline")`.
   - `loadItemBroken(String sku)` catches `IOException` and throws `new InventoryException(sku, "load failed: " + e.getMessage())` without passing `e`.
   - `loadItemChained(String sku)` catches `IOException` and throws `new InventoryException(sku, "load failed", e)`.
3. Call both from `main`, print both stack traces, and write a helper `static Throwable rootCause(Throwable t)` that walks `t.getCause()` to the bottom. Verify that `rootCause` finds `IOException` for `loadItemChained` and stops at `InventoryException` for `loadItemBroken`.

**Done when:** you can see the difference between chained and unchained stack traces and `rootCause` extracts the original `IOException`.

## Exercise 5: Exception cost vs sealed result

Create `ControlFlowBenchmark.java`:

1. Generate an array of `200_000` strings where half are valid integers (`"42"`) and half are invalid (`"not-a-number"`).
2. Implement two parsers:
   - `parseWithException(String s)` using `Integer.parseInt(s)` inside `try / catch (NumberFormatException _)`, returning a `sealed interface ParseResult` (`record Ok(int value)` / `record Invalid(String raw)`).
   - `parseWithPrecheck(String s)` validating digits first before calling `Integer.parseInt(s)` so invalid inputs return `new Invalid(s)` without throwing.
3. Warm up both methods once, then time each over all `200_000` inputs using `System.nanoTime()` and print the millisecond difference.

**Done when:** you have measured the stack-trace overhead of using exceptions for expected invalid inputs.
