# Packages, modules, and access control

All examples target Java 25 LTS and compile without preview flags.

## Table of contents

- [1. Static imports and Java 25 module imports](#1-static-imports-and-java-25-module-imports)
- [2. Why JPMS exists](#2-why-jpms-exists)
- [3. `module-info.java`: `requires`, `exports`, and implied readability](#3-module-infojava-requires-exports-and-implied-readability)
- [4. Strong encapsulation, `opens`, and deep reflection](#4-strong-encapsulation-opens-and-deep-reflection)
- [5. Split packages](#5-split-packages)
- [6. Named, automatic, and unnamed modules](#6-named-automatic-and-unnamed-modules)
- [7. Modular JARs, `jdeps`, and `jlink`](#7-modular-jars-jdeps-and-jlink)
- [8. `ServiceLoader` with `uses` and `provides ... with`](#8-serviceloader-with-uses-and-provides--with)
- [Exercises](#exercises)

## 1. Static imports and Java 25 module imports

### Static imports

`import static` pulls static fields, methods, and nested types (like `Map.Entry`) directly into scope so you can use them without the enclosing class prefix:

```java
import static java.lang.Math.PI;
import static java.lang.Math.sqrt;

double radius = sqrt(area / PI);
```

Use static imports sparingly. They help in tests (`assertEquals`, `assertThrows`) and math-heavy code where repeating `Math.` adds noise. Wildcard static imports (`import static Foo.*;`) hide where a member comes from. Worse, a local or inherited member silently shadows a static import, while two wildcard static imports with the same name trigger a compile-time ambiguity error.

### Module imports in Java 25

Java 25 finalized JEP 511, which adds `import module`:

```java
import module java.base;

public class Main {
    public static void main(String[] args) {
        List<String> names = List.of("ada", "linus");
        Path file = Path.of("notes.txt");
        BigDecimal price = new BigDecimal("19.99");
        System.out.println(names + " " + file + " " + price);
    }
}
```

One line imports every public top-level type from every package that `java.base` exports to your module, including `java.util`, `java.nio.file`, `java.math`, `java.time`, and `java.util.stream` (not JDK-internal qualified exports). It also pulls in packages exported by modules that the target module `requires transitive`.

Two practical rules to know:

- **Works without `module-info.java`.** You can use `import module` in regular classpath code, not only inside named modules.
- **Import precedence.** If two module imports export a class with the same simple name, `javac` rejects the ambiguous reference. Importing `java.base` and `java.sql` together makes `Date` ambiguous (`java.util.Date` vs `java.sql.Date`). Precedence runs in a strict order: single-type imports (`import java.util.Date;`) beat package wildcard imports (`import java.util.*;`), which beat module imports (`import module java.sql;`).

## 2. Why JPMS exists

Before Java 9, the JVM loaded everything from a flat classpath. That design had three real failures at scale:

1. **No encapsulation above the package.** If package `com.acme.http` needed a helper class from `com.acme.internal`, that helper had to be `public`. Once a class is `public` on the classpath, every consumer in the world can call it, lock onto your internals, and break when you refactor.
2. **Runtime surprises instead of startup checks.** If a required JAR was missing from `-cp`, the app started fine and crashed hours later with `NoClassDefFoundError` when a rare branch executed.
3. **Classpath shadowing.** Put two versions of the same library on `-cp` and the JVM silently loads whichever class appears first, mixing old and new classes from the same library.

JPMS adds a module layer above packages. A module is a named group of packages with an explicit descriptor (`module-info.java`) stating what it depends on and what it exposes. The JVM verifies the resolved module graph at startup, refuses to boot if a required module is missing or a package is split across resolved modules, and blocks access to unexported packages even when their classes are `public`.

## 3. `module-info.java`: `requires`, `exports`, and implied readability

Place `module-info.java` at the root of a module's source directory (not inside a package folder):

```java
module com.acme.orders {
    requires java.logging;
    requires transitive com.acme.money;

    exports com.acme.orders.api;
    exports com.acme.orders.internal.metrics to com.acme.admin;
}
```

### `requires` and `requires transitive`

- **`requires mod;`** declares a compile-time and runtime dependency on `mod`. Every module implicitly requires `java.base`, so you never write `requires java.base;`.
- **`requires transitive mod;`** grants implied readability. Suppose `com.acme.orders` has a public method `Money total()` where `Money` lives in `com.acme.money`. Any caller of `com.acme.orders` receives a `Money` instance. If `orders` only writes `requires com.acme.money;`, every downstream module calling `total()` fails to compile unless it also adds `requires com.acme.money;`. Marking the dependency `requires transitive` passes readability along automatically.
- **`requires static mod;`** makes `mod` required at compile time and optional at runtime. One catch: `requires static` does NOT trigger resolution of `mod` at runtime even if its JAR is sitting on `-p`. Another module must `requires` it normally, or you must pass `--add-modules mod` at launch.

### `exports` and qualified exports

- **`exports pkg;`** exposes `public` top-level types in `pkg` (along with their `public` and `protected` members, including `protected` nested types for subclasses) to modules that read this module.
- **Exports are not recursive.** Writing `exports com.acme.orders;` does NOT export `com.acme.orders.internal`. Every exported package must be listed explicitly.
- **Qualified exports (`exports pkg to modA, modB;`)** restrict a package to specific named modules. Use this when a multi-module project shares internal plumbing between sibling modules without exposing it to external users.

Cross-module access requires three conditions to pass: the caller's module must read the declaring module, the declaring module must export that package to the caller, and the top-level type must be `public` with the accessed member `public` (or `protected` to a subclass). Code inside the same module does not need `exports`.

## 4. Strong encapsulation, `opens`, and deep reflection

`exports` allows normal compile-time and runtime access to `public` types and their accessible members. It does NOT allow deep reflection (`Field`, `Method`, or `Constructor.setAccessible(true)`) on non-public (`private`, package-private, or `protected`) members or non-public types.

Frameworks like Spring, Hibernate, Jackson, and JUnit rely on deep reflection to inject private fields, instantiate package-private classes, or serialize records and POJOs. When a framework calls `setAccessible(true)` on a non-public member in a non-open package (or any member in an unexported, non-open package), Java throws `java.lang.reflect.InaccessibleObjectException`.

JPMS separates compile-time API from runtime reflection with `opens`:

| Directive | Compile-time access to `public` | Runtime reflection (including `setAccessible(true)`) |
| --- | --- | --- |
| neither | No | No |
| `exports pkg;` | Yes | Public members only (no `setAccessible(true)` on non-public) |
| `opens pkg;` | No | Yes |
| `exports pkg;` + `opens pkg;` | Yes | Yes |

Variants of `opens`:

- **`opens com.acme.model;`** opens the package to all modules for runtime reflection while keeping it invisible at compile time.
- **`opens com.acme.model to com.fasterxml.jackson.databind, org.hibernate.orm.core;`** restricts runtime reflection to named frameworks.
- **`open module com.acme.app { ... }`** opens every package in the module for runtime reflection, while still enforcing `exports` at compile time. Putting an individual `opens` directive inside an `open module` is a compile error because every package is already open.

### The `--add-opens` escape hatch

When a third-party library reflects into a JDK internal package (like `java.base/java.lang`) or a module you do not own, you cannot edit its `module-info.java`. Pass a JVM flag at launch instead:

```powershell
# Open to a specific named module
java --add-opens com.acme.secret/com.acme.secret.hidden=com.acme.inspector -p out -m com.acme.inspector/com.acme.inspector.Main

# Open to legacy libraries running on the classpath (unnamed module)
java --add-opens java.base/java.lang=ALL-UNNAMED -cp app.jar com.acme.Main
```

Treat `--add-opens` as a temporary bridge for legacy libraries, not a default architecture.

## 5. Split packages

A split package happens when two modules contain classes in the exact same package name, for example both `mod.a` and `mod.b` define classes in `com.acme.util`.

JPMS forbids split packages among resolved modules in the same module layer, even if neither module exports that package:

- `javac` rejects a split package at compile time when a module reads another module that exports that same package.
- If two modules share an unexported package, `javac` compiles them, and then `java` refuses to start with `java.lang.LayerInstantiationException` if both modules are resolved in the same layer.
- If a package is split between a named module on `-p` and the unnamed module on `-cp`, the JVM starts without error, and the named module silently shadows the classpath classes.

Split packages are one of the biggest blockers when modularizing old codebases. Older libraries routinely dropped utility classes into shared namespaces across multiple JARs. Under JPMS, each package must belong to exactly one module.

## 6. Named, automatic, and unnamed modules

Real projects rarely switch every dependency to JPMS overnight. Java defines three module kinds so classpath JARs and modular JARs can coexist during migration:

| Kind | Where it lives | Has `module-info.class` | Can read | Readable by |
| --- | --- | --- | --- | --- |
| **Named module** | `--module-path` (`-p`) | Yes | Modules it `requires`, `java.base`, and `requires transitive` dependencies | Modules that `requires` it (or transitively read it), automatic modules, and the unnamed module |
| **Automatic module** | `--module-path` (`-p`) | No | All resolved modules (JDK and `-p`) and the unnamed module | Named modules that `requires` it, other automatic modules, and the unnamed module |
| **Unnamed module** | `--class-path` (`-cp`) | Ignored even if present | All resolved modules | Automatic modules and other unnamed-module classes only |

Look closely at the bottom-right cell. A named module CANNOT `requires` the unnamed module. That is the whole reason automatic modules exist.

### How automatic modules work

When you drop a legacy JAR (no `module-info.class`) onto `--module-path`, the JVM turns it into an automatic module:

1. It exports and opens every package it contains.
2. It implicitly reads every other resolved module (and grants `requires transitive` to all other resolved automatic modules), plus it can read the classpath (the unnamed module).
3. Its module name comes from the `Automatic-Module-Name` entry in `META-INF/MANIFEST.MF`.

If the JAR lacks `Automatic-Module-Name`, the JVM derives a name from the filename by stripping version numbers and replacing punctuation with dots (`my-utils-2.4.1.jar` becomes `my.utils`). Filename-derived names are brittle because renaming a JAR breaks every `module-info.java` that requires it. If you publish a library that is not yet modularized, always add `Automatic-Module-Name: com.example.myutils` to its manifest so consumers can safely `requires` it before you add `module-info.java`.

## 7. Modular JARs, `jdeps`, and `jlink`

### Compiling and packaging modular JARs

For a multi-module source tree laid out as `src/<module-name>/module-info.java`, `javac` can compile a root module and all its dependencies in one pass using `--module-source-path` and `-m`:

```powershell
javac -d out --module-source-path src -m com.demo.app
```

To compile multiple root modules at once (for example, an app plus independent plugin modules), list them with commas: `-m com.demo.cli,com.demo.provider.upper,com.demo.provider.reverse`.

You can also compile modules one by one, passing already-compiled modules on `-p`:

```powershell
javac -d out/com.demo.model src/com.demo.model/module-info.java src/com.demo.model/com/demo/model/Item.java
javac -p out -d out/com.demo.app src/com.demo.app/module-info.java src/com.demo.app/com/demo/app/Main.java
```

Package a modular JAR with `jar`. Passing `--main-class` writes the entry point directly into `module-info.class` (not only `MANIFEST.MF`):

```powershell
jar --create --file mods/com.demo.app.jar --main-class com.demo.app.Main -C out/com.demo.app .
```

Because the main class is embedded in the module descriptor, you can run the module by name alone:

```powershell
java -p mods -m com.demo.app
```

You can inspect any modular JAR's descriptor without unpacking it:

```powershell
jar --describe-module --file mods/com.demo.app.jar
```

### Inspecting dependencies with `jdeps`

`jdeps` analyzes bytecode in JARs and class directories to report module and package dependencies:

```powershell
jdeps --module-path mods -s mods/com.demo.app.jar
```

Useful flags:

- `-s` prints a concise summary of module dependencies.
- `--jdk-internals` flags any code calling encapsulated `sun.*` or `com.sun.*` APIs.
- `--generate-module-info dir` drafts a starter `module-info.java` from an existing classpath JAR.

### Building custom runtimes with `jlink`

A full JDK install is hundreds of megabytes. If your application and the modules it links are all named modules (no automatic modules in the linked graph), `jlink` bundles only the needed JDK modules plus your app into a standalone runtime image:

```powershell
jlink --module-path mods --add-modules com.demo.app --launcher run-demo=com.demo.app/com.demo.app.Main --output build/runtime
```

Two `jlink` quirks to expect:

- **No automatic service binding.** Unlike `java`, `jlink` does NOT automatically pull in `ServiceLoader` provider modules (passing `--bind-services` pulls in every matching JDK service provider too, bloating the image). List the specific provider modules you want in `--add-modules`.
- **Fresh output directory.** `jlink` fails if the `--output` directory already exists, so remove it before re-running.

The resulting `build/runtime` directory contains a stripped-down JVM, only the required JDK modules, your application modules, and a `bin/run-demo.bat` launcher. You can ship that directory to a machine without a JDK installed.

## 8. `ServiceLoader` with `uses` and `provides ... with`

`ServiceLoader` decouples an interface from its implementations so you can plug in new providers just by dropping a JAR onto the module path.

In JPMS, wiring happens in `module-info.java` across three roles:

1. **SPI module** defines and exports the service interface:

```java
module com.demo.spi {
    exports com.demo.spi;
}
```

2. **Provider module** implements the interface and registers it with `provides ... with`. Notice that the provider does NOT export its implementation package:

```java
module com.demo.provider.upper {
    requires com.demo.spi;
    provides com.demo.spi.TextFormatter
        with com.demo.provider.upper.UpperFormatter;
}
```

3. **Consumer module** declares `uses` and loads implementations at runtime:

```java
module com.demo.cli {
    requires com.demo.spi;
    uses com.demo.spi.TextFormatter;
}
```

```java
ServiceLoader<TextFormatter> loader = ServiceLoader.load(TextFormatter.class);
for (TextFormatter formatter : loader) {
    System.out.println(formatter.name() + " -> " + formatter.format("hello"));
}
```

Three details that trip people up:

- **Constructor vs `provider()` factory.** By default `ServiceLoader` calls a `public` no-arg constructor on the provider class. If you want custom wiring or a singleton, define `public static TextFormatter provider()` on the provider class instead; when present, `ServiceLoader` calls that factory method instead of a constructor. Either way, the provider class itself must be `public`, even though its package is not exported.
- **Filtering before instantiation via `loader.stream()`.** Iterating `loader` lazily instantiates each provider as `next()` advances, so you cannot inspect a provider's class without constructing it first. Calling `loader.stream()` yields `ServiceLoader.Provider<T>` handles so you can check `p.type()` or filter before calling `p.get()`.
- **Classpath contrast.** On the classpath (without `module-info.java`), providers register by placing a text file at `META-INF/services/com.demo.spi.TextFormatter` containing the fully qualified class name. JPMS replaces those text files with compiler-checked `uses` and `provides ... with` clauses.

---

# Exercises

Work through these in `core/packages/`. Run all `javac`, `java`, `jar`, `jdeps`, and `jlink` commands from `core/packages/` in PowerShell.

## Exercise 1: Java 25 module imports and ambiguity

Create `ex1/ImportLab.java` (no `module-info.java` needed):

1. Write `import module java.base;` at the top and use `List`, `Path`, `BigDecimal`, and `Instant` without any package-level imports. Run directly with `java ex1/ImportLab.java` (or `javac ex1/ImportLab.java` followed by `java -cp ex1 ImportLab`) to confirm it works in unnamed-module code.
2. Add `import module java.sql;` and declare `Date today = new Date();`. Compile and read the exact ambiguity error from `javac`.
3. Resolve the collision by adding `import java.util.Date;` while keeping both `import module` declarations.
4. Add `import static java.lang.Math.*;` and a local `static int max(int a, int b)` method in `ImportLab` that returns `-1`. Call `max(3, 9)` and confirm whether the local method or `Math.max` wins.

**Done when:** you have seen the `Date` collision, resolved it with a single-type import, and verified static-import shadowing.

## Exercise 2: Multi-module build, encapsulation, and `requires transitive`

Create a 3-module tree under `ex2/src/`:

- `com.demo.model`:
  - Exports `com.demo.model` containing `public record Order(String id, int cents) {}`.
  - Contains an unexported package `com.demo.model.secret` with `public class InternalAudit { public static String tag() { return "INTERNAL"; } }`.
- `com.demo.service`:
  - Requires `com.demo.model` (start WITHOUT `transitive`).
  - Exports `com.demo.service` with `public class OrderService` having `public Order sampleOrder()`.
- `com.demo.app`:
  - Requires ONLY `com.demo.service` (do NOT add `requires com.demo.model;`).
  - `Main` calls `var order = new OrderService().sampleOrder(); System.out.println(order.id());`.

Steps:

1. Compile all three modules into `ex2/out` with `javac -d src/ex2/out --module-source-path src/ex2/src -m com.demo.app`.
2. Observe why `com.demo.app` fails to compile when accessing `order.id()` (or `Order`) even though `OrderService` is exported.
3. Change `com.demo.service/module-info.java` to `requires transitive com.demo.model;`. Recompile and run with `java -p ex2/out -m com.demo.app/com.demo.app.Main`.
4. run `java -p src/ex2/out -m com.demo.app/com.demo.app.Main`
5. Now try importing `com.demo.model.secret.InternalAudit` from `com.demo.app.Main` and confirm `javac` blocks access even though `InternalAudit` is `public`.

**Done when:** you have seen both the missing `requires transitive` error and the unexported `public` class error, and your app runs cleanly.

## Exercise 3: Deep reflection, `opens`, `--add-opens`, and split packages

Create a 2-module tree under `ex3/src/`:

- `com.demo.vault`:
  - Exports `com.demo.vault` with `public class Vault { private final String code = "7391"; }`.
  - Does NOT open `com.demo.vault`.
- `com.demo.inspector`:
  - Requires `com.demo.vault`.
  - `Main` (`public static void main(String[] args) throws Exception`) creates a `Vault`, gets `Vault.class.getDeclaredField("code")`, calls `field.setAccessible(true)`, and prints `field.get(vault)`.

Steps:

1. Compile both modules with `javac -d src/ex3/out --module-source-path src/ex3/src -m com.demo.inspector` and run `java -p src/ex3/out -m com.demo.inspector/com.demo.inspector.Main`. Observe the `InaccessibleObjectException`.
2. Re-run the exact same compiled code with `--add-opens com.demo.vault/com.demo.vault=com.demo.inspector` and confirm it prints `7391`.
`java --add-opens com.demo.vault/com.demo.vault=com.demo.inspector -p src/ex3/out -m com.demo.inspector/com.demo.inspector.Main`
3. Remove the `--add-opens` flag, add `opens com.demo.vault to com.demo.inspector;` in `com.demo.vault/module-info.java`, recompile, and confirm it works without CLI flags.
4. **Split package test:** add an empty class `package com.demo.vault; public class Intruder {}` inside `ex3/src/com.demo.inspector/com/demo/vault/Intruder.java` and try compiling. Read the exact split-package error from `javac`, then delete `Intruder.java`.

**Done when:** you have triggered `InaccessibleObjectException`, bypassed it via `--add-opens`, fixed it cleanly with qualified `opens`, and triggered a split-package error.

## Exercise 4: Modular `ServiceLoader` plugins

Create a 4-module tree under `ex4/src/`:

- `com.demo.spi`: exports `com.demo.spi` containing `public interface TextFormatter { String name(); String format(String input); }`.
- `com.demo.cli`: requires `com.demo.spi`, declares `uses com.demo.spi.TextFormatter;`. Its `Main` loads all providers via `ServiceLoader.load(TextFormatter.class)` and prints each formatter's output for `"java 25 modules"`.
- `com.demo.provider.upper`: requires `com.demo.spi`, declares `provides com.demo.spi.TextFormatter with com.demo.provider.upper.UpperFormatter;`. Do NOT export `com.demo.provider.upper`.
- `com.demo.provider.reverse`: requires `com.demo.spi`, declares `provides com.demo.spi.TextFormatter with com.demo.provider.reverse.ReverseFormatter;`. Make `ReverseFormatter`'s constructor `private` and supply a `public static TextFormatter provider()` factory method instead (keep the class itself `public`).

Steps:

1. Compile all 4 modules into `ex4/out` with `javac -d ex4/out --module-source-path ex4/src -m com.demo.cli,com.demo.provider.upper,com.demo.provider.reverse`, then package each one as its own JAR inside `ex4/mods/` (set `--main-class com.demo.cli.Main` on `com.demo.cli.jar`).
2. Run `java -p ex4/mods -m com.demo.cli` and verify both providers are discovered.
3. Move `com.demo.provider.reverse.jar` out of `ex4/mods/` and re-run without recompiling anything. Confirm only `UpperFormatter` runs, then move it back.

**Done when:** `com.demo.cli` discovers both unexported providers dynamically, including the one instantiated through `provider()`, and responds to adding or removing provider JARs without recompilation.

## Exercise 5: Automatic modules, `jdeps`, and `jlink`

Reuse your modular JARs from Exercise 4 (`ex4/mods/`):

1. **Inspect with `jdeps`:** run `jdeps --module-path ex4/mods -s ex4/mods/com.demo.cli.jar` and `jar --describe-module --file ex4/mods/com.demo.cli.jar`. Read the output and confirm `uses` and `main-class` appear in the descriptor.
2. **Automatic module test:** create a tiny non-modular class `com.legacy.Banner` (no `module-info.java`), compile it into `ex4/legacy-out`, write the manifest using ASCII encoding (PowerShell 5.1's `>` writes UTF-16LE, which breaks `jar`), and package it into `ex4/mods/legacy-banner-1.0.jar`:

```powershell
Set-Content -Path ex4/manifest.mf -Encoding Ascii -Value "Automatic-Module-Name: com.legacy.banner"
jar --create --file ex4/mods/legacy-banner-1.0.jar --manifest ex4/manifest.mf -C ex4/legacy-out .
jar --describe-module --file ex4/mods/legacy-banner-1.0.jar
```

Confirm Java recognizes it as an automatic module named `com.legacy.banner`.

3. **Custom runtime with `jlink`:** first try adding `com.legacy.banner` to `--add-modules` to confirm `jlink` rejects linking an automatic module into a runtime image. Then link only your named modules into `ex4/runtime` (delete `ex4/runtime` first if re-running):

```powershell
jlink --module-path ex4/mods --add-modules com.demo.cli,com.demo.provider.upper,com.demo.provider.reverse --launcher format-cli=com.demo.cli/com.demo.cli.Main --output ex4/runtime
```

Notice we list both provider modules explicitly because `jlink` does not bind services automatically.

4. Run `ex4\runtime\bin\format-cli.bat` and compare the folder size of `ex4/runtime` against your full JDK installation.

**Done when:** you have inspected a modular JAR with `jdeps`, verified `Automatic-Module-Name` on a legacy JAR, seen `jlink` reject an automatic module, and executed your app from a self-contained `jlink` runtime image.
