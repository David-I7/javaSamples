# Java Platform & Development Environment

The examples use **Java 25 LTS** as the reference release. Most concepts
also apply to earlier supported Java releases.

## Table of contents

- [1. What is Java?](#1-what-is-java)
- [2. JDK, JVM and JRE](#2-jdk-jvm-and-jre)
- [3. Java distributions and vendors](#3-java-distributions-and-vendors)
- [4. Java versions, releases and LTS](#4-java-versions-releases-and-lts)
- [5. The Java compilation and execution lifecycle](#5-the-java-compilation-and-execution-lifecycle)
- [6. The `main` method and the Java launcher](#6-the-main-method-and-the-java-launcher)
- [7. Essential command-line tools](#7-essential-command-line-tools)
- [8. Classpath and module path](#8-classpath-and-module-path)
- [9. Environment variables and installation configuration](#9-environment-variables-and-installation-configuration)
- [10. IDEs and development environments](#10-ides-and-development-environments)
- [11. Source-file organization and naming](#11-source-file-organization-and-naming)
- [12. Source-file launch mode](#12-source-file-launch-mode)
- [13. Common mistakes and misconceptions](#13-common-mistakes-and-misconceptions)
- [Exercises](#exercises)
- [Knowledge Checklist](#knowledge-checklist)
- [Documentation & Reference Links](#documentation--reference-links)

------------------------------------------------------------------------

## 1. What is Java?

Java is both a **programming language** and part of a broader **software
platform**.

The language defines syntax and semantics: classes, interfaces, types,
expressions, statements, generics, exceptions, and so on.

The platform provides the runtime and standard libraries needed to
execute Java programs. It includes the Java Virtual Machine (JVM), the
Java class libraries, and development tools.

A useful distinction:

-   **Java language**: the rules for writing Java source code.
-   **Java SE (Java Platform, Standard Edition)**: the core platform
    specification and APIs used for general-purpose Java applications.
-   **JDK (Java Development Kit)**: the tools and runtime implementation
    used to develop and run Java applications.
-   **JVM (Java Virtual Machine)**: the abstract machine that executes
    Java bytecode.

Java is statically typed: types are checked by the compiler. It is also
strongly associated with object-oriented programming, although it
supports procedural and functional styles too.

### Why Java bytecode?

Java source code is normally compiled into an intermediate
representation called **bytecode**. A JVM implementation for a
particular operating system and processor executes that bytecode.

This gives Java substantial portability: a compiled class can generally
run on any compatible JVM implementation, without recompiling the source
for that operating system.

The familiar phrase is:

> Write once, run anywhere.

This is conditional on using compatible Java versions, available APIs,
native dependencies, and platform-specific behavior. It does not mean
every Java application is automatically portable.

------------------------------------------------------------------------

## 2. JDK, JVM and JRE

These terms describe different layers.

### JVM --- Java Virtual Machine

The JVM is the execution environment for Java bytecode. The JVM
specification describes the behavior an implementation must provide;
HotSpot is the JVM implementation commonly distributed by Oracle and
several OpenJDK vendors.

At a high level, the JVM:

-   Loads class files.
-   Verifies bytecode.
-   Links and initializes classes.
-   Executes bytecode.
-   Manages memory and garbage collection.
-   May compile frequently executed bytecode into native machine code
    using a Just-In-Time (JIT) compiler.

The JVM is not the Java language itself. Other languages, including
Kotlin and Scala, can also compile to JVM bytecode.

### JRE --- Java Runtime Environment

Historically, the JRE meant the JVM plus the libraries and files needed
to run Java applications, without the full development toolchain.

In modern Java distributions, a separately downloadable JRE is not
always provided. A JDK installation normally contains everything needed
to run Java applications. Custom runtime images can be created with
`jlink`.

Therefore, do not assume that installing a JDK and installing a separate
JRE are two required steps.

### JDK --- Java Development Kit

The JDK contains the runtime plus development tools. Common tools
include:

-   `java`: launches Java applications.
-   `javac`: compiles Java source files.
-   `jar`: creates and manipulates JAR archives.
-   `javadoc`: generates API documentation.
-   `jshell`: interactive Java shell.
-   `javap`: disassembles class files.
-   `jlink`: creates custom runtime images.
-   `jdeps`: analyzes class and module dependencies.
-   `jcmd`, `jstack`, `jmap`, `jfr`: diagnostic and monitoring tools.

A simplified relationship:

``` text
JDK
├── Development tools (javac, jar, javadoc, jshell, ...)
└── Runtime
    ├── JVM
    └── Java platform modules and libraries
```

The exact layout and included tools can vary by JDK vendor and
distribution.

------------------------------------------------------------------------

## 3. Java distributions and vendors

OpenJDK is the open-source reference implementation and development
project for the Java platform. Multiple vendors build and distribute JDK
binaries.

Examples include:

-   Eclipse Temurin (Adoptium)
-   Oracle JDK
-   Amazon Corretto
-   Azul Zulu
-   Microsoft Build of OpenJDK
-   Red Hat build of OpenJDK

For ordinary development, choose a reputable distribution that supports
your target Java release and operating systems. Different distributions
can have different licensing, support, update, and packaging policies.

Useful links:

-   [OpenJDK](https://openjdk.org/)
-   [Adoptium / Eclipse Temurin](https://adoptium.net/)
-   [Oracle Java
    downloads](https://www.oracle.com/java/technologies/downloads/)
-   [Amazon Corretto](https://aws.amazon.com/corretto/)

Do not assume that every vendor's support policy or update schedule is
identical.

------------------------------------------------------------------------

## 4. Java versions, releases and LTS

Java receives feature releases on a regular cadence. Some releases are
designated **Long-Term Support (LTS)** by vendors, meaning they receive
an extended support period under that vendor's policy.

Common LTS releases include Java 8, 11, 17, 21 and 25. Java 25 is the
current LTS reference for this chapter.

Important concepts:

-   **Feature release**: a numbered Java release, such as 21 or 25.
-   **LTS**: a release for which a vendor offers a longer support
    window.
-   **Patch/update release**: a maintenance release containing fixes and
    security updates.
-   **Preview feature**: a feature made available for evaluation,
    typically requiring an explicit compiler/runtime flag; preview
    features may change or be removed.
-   **Deprecated API/feature**: still present but discouraged; it may be
    removed in a future release.

### Source version, target version and runtime version

These are related but distinct:

-   The **JDK version** is the version of the installed development kit.
-   The **source language level** controls which language syntax the
    compiler accepts.
-   The **target release** controls the class-file version emitted by
    the compiler.
-   The **runtime version** is the JVM version that executes the
    application.

Prefer `javac --release N` when compiling for a specific Java release.
It configures the language rules, class-file target, and documented
platform APIs for that release.

For example, with a JDK that supports Java 25:

``` bash
javac --release 21 Main.java
```

This compiles against the Java 21 API surface and emits Java
21-compatible class files, subject to the compiler's support.

A newer JVM can generally run older class files, but an older JVM cannot
run class files that use a newer class-file version. Also, compiling to
an older target does not make newer APIs available.

### Check the installed version

``` bash
java -version
javac -version
```

These commands may report different installations if your `PATH` points
to different locations. Check both.

------------------------------------------------------------------------

## 5. The Java compilation and execution lifecycle

A typical Java application follows this sequence:

``` text
Main.java
   |
   | javac
   v
Main.class  (bytecode)
   |
   | java
   v
JVM starts
   |
   v
Class loading
   |
   v
Verification, linking and initialization
   |
   v
Execution (interpreter and/or JIT-compiled code)
```

### Step 1: Write source code

Java source files conventionally use the `.java` extension.

Example, `Main.java`:

``` java
public class Main {
    public static void main(String[] args) {
        System.out.println("Hello, Java!");
    }
}
```

The public top-level class is named `Main`, so the source file is named
`Main.java`.

### Step 2: Compile

``` bash
javac Main.java
```

The compiler checks syntax and types, then emits a class file:

``` text
Main.class
```

Compilation errors prevent the corresponding class file from being
produced successfully.

### Step 3: Execute

``` bash
java Main
```

Pass the class name, not `Main.class`. The launcher locates the class
using the classpath or module path and starts the JVM.

Expected output:

``` text
Hello, Java!
```

### What happens inside the JVM?

At a simplified level:

1.  **Loading**: a class loader finds the class's bytecode and creates
    its runtime representation.
2.  **Verification**: the JVM checks that the bytecode obeys structural
    and safety constraints.
3.  **Preparation**: storage for class-level variables is allocated and
    initialized to default values.
4.  **Resolution**: symbolic references are resolved, potentially
    lazily.
5.  **Initialization**: static initializers and static field
    initializers execute in the required order.
6.  **Execution**: bytecode is interpreted and/or compiled to native
    machine code by the JIT.

The JVM specification describes loading, linking and initialization in
more detail. This is a conceptual overview, not a complete account of
every implementation detail.

------------------------------------------------------------------------

## 6. The `main` method and the Java launcher

A conventional entry point is:

``` java
public static void main(String[] args)
```

Its parts:

-   `public`: the launcher can access the method.
-   `static`: the method can be invoked without first creating an
    instance.
-   `void`: it does not return a value to the caller.
-   `main`: the conventional entry-point name.
-   `String[] args`: command-line arguments.

Example:

``` java
public class Arguments {
    public static void main(String[] args) {
        for (int i = 0; i < args.length; i++) {
            System.out.println(i + ": " + args[i]);
        }
    }
}
```

Run:

``` bash
javac Arguments.java
java Arguments alpha "two words" 42
```

The argument array contains three strings. The quotes group `two words`
into one command-line argument; the quotes themselves are not included.

Recent Java releases also support more flexible forms of launching
simple source code and instance `main` methods. Learn the conventional
entry point first, then consult the launcher documentation for the exact
rules of the Java release you use.

------------------------------------------------------------------------

## 7. Essential command-line tools

### `java`

Launches a Java application.

``` bash
java Main
java -cp out Main
java -jar application.jar
java -version
```

Useful options:

-   `-cp` or `-classpath`: specifies where classes and JAR dependencies
    are found.
-   `-jar`: launches an executable JAR using its manifest entry point.
-   `-version` / `--version`: displays version information.
-   `--help`: displays launcher help.

### `javac`

Compiles Java source code.

``` bash
javac Main.java
javac -d out src/com/example/Main.java
javac -cp "lib/example.jar" -d out src/com/example/Main.java
javac --release 21 -d out src/com/example/Main.java
```

Useful options:

-   `-d`: output directory for generated class files.
-   `-cp` / `-classpath`: classpath for resolving dependencies.
-   `--release`: language, class-file and platform API target.
-   `-encoding`: source-file encoding.
-   `-g`: debug information.
-   `-parameters`: stores formal parameter names for reflection.

### `jar`

Creates and inspects JAR archives. A JAR is a ZIP-based archive format
commonly used to package class files, resources and metadata.

``` bash
jar --create --file app.jar -C out .
jar --list --file app.jar
jar --extract --file app.jar
```

An executable JAR commonly declares its entry point in
`META-INF/MANIFEST.MF`, for example:

``` text
Main-Class: com.example.Main
```

Then it can be launched with:

``` bash
java -jar app.jar
```

A JAR is not automatically a fat/uber JAR. A normal JAR may not include
its external dependencies.

### `jshell`

An interactive shell for evaluating Java statements and expressions:

``` bash
jshell
```

Example:

``` java
int x = 10;
int y = 20;
System.out.println(x + y);
```

Useful for experimenting with APIs and language features without
creating a complete project.

### `javadoc`

Generates API documentation from source comments and declarations:

``` bash
javadoc -d docs src/com/example/*.java
```

### `javap`

Displays information about compiled class files:

``` bash
javap -c Main
javap -p Main
javap -verbose Main
```

-   `-c`: displays bytecode instructions.
-   `-p`: includes private members.
-   `-verbose`: displays detailed class-file information.

### Other tools to recognize

-   `jlink`: creates a custom runtime image containing selected modules.
-   `jdeps`: analyzes class-file and module dependencies.
-   `jcmd`: sends diagnostic commands to a running JVM.
-   `jstack`: obtains thread stack traces.
-   `jmap`: obtains heap-related information.
-   `jfr`: works with Java Flight Recorder recordings.

You do not need to master diagnostic tools in this chapter. Recognize
their purposes; study them more deeply in the JVM and performance
chapters.

------------------------------------------------------------------------

## 8. Classpath and module path

The JVM needs to locate application classes and dependencies.

### Classpath

The **classpath** identifies directories and JAR files containing
classes and resources.

Example project layout:

``` text
project/
├── src/
│   └── Main.java
└── lib/
    └── library.jar
```

Compile with the library:

``` bash
javac -cp lib/library.jar -d out src/Main.java
```

Run with both the compiled output and dependency:

``` bash
java -cp "out:lib/library.jar" Main
```

On Windows, use a semicolon (`;`) as the classpath separator:

``` powershell
java -cp "out;lib/library.jar" Main
```

On Linux and macOS, use a colon (`:`).

The classpath is not the same as the operating system's `PATH`:

-   `PATH` helps the shell locate executables such as `java` and
    `javac`.
-   `CLASSPATH` or `-cp` helps Java locate classes and resources.

Prefer specifying `-cp` explicitly or configuring it through a build
tool rather than relying on a global `CLASSPATH` environment variable.

### Module path

The Java Platform Module System (JPMS) adds explicit module boundaries
and dependency declarations.

-   The **classpath** is traditionally used for ordinary classpath
    applications and unnamed modules.
-   The **module path** is used to locate named modules.
-   A named module normally declares its dependencies and exported
    packages in `module-info.java`.

You will study JPMS in the Packages, Modules & Access Control chapter.
For now, understand that classpath and module path are related but not
interchangeable concepts.

------------------------------------------------------------------------

## 9. Environment variables and installation configuration

### `JAVA_HOME`

`JAVA_HOME` conventionally points to the root directory of a JDK
installation.

Example locations:

-   Windows: `C:\Program Files\Java\jdk-25`
-   Linux: `/usr/lib/jvm/<jdk-directory>`

The exact path depends on the distribution and installation method.

### `PATH`

Add the JDK's `bin` directory to `PATH` so commands such as `java`,
`javac` and `jshell` can be launched from a terminal.

Conceptually:

``` text
JAVA_HOME = /path/to/jdk
PATH includes $JAVA_HOME/bin
```

On Windows, the corresponding path expression is typically
`%JAVA_HOME%\bin`.

### Verify which executable is being used

Linux/macOS:

``` bash
which java
which javac
```

Windows Command Prompt:

``` cmd
where java
where javac
```

PowerShell:

``` powershell
Get-Command java
Get-Command javac
```

If multiple JDKs are installed, the first matching executable on `PATH`
is generally the one launched by the shell. IDEs and build tools may use
a separately configured JDK.

------------------------------------------------------------------------

## 10. IDEs and development environments

An IDE provides editing, navigation, refactoring, compilation/build
integration, debugging and test-running features.

Common Java IDEs:

-   IntelliJ IDEA
-   Eclipse IDE
-   Visual Studio Code with Java extensions

Understand the difference between:

-   **Project SDK / JDK**: the JDK used by the IDE for the project.
-   **Language level**: the Java language features accepted by the
    project.
-   **Compiler target**: the Java release for which the project is
    compiled.
-   **Runtime configuration**: the JVM used to run a particular
    application or test.

These settings can differ. A project may compile against Java 21 while
the IDE itself runs on a different Java version.

For the initial exercises, use both a terminal and an IDE. The terminal
makes the compilation process explicit; the IDE helps with navigation
and debugging.

------------------------------------------------------------------------

## 11. Source-file organization and naming

A conventional Java source tree looks like this:

``` text
my-app/
├── src/
│   └── com/
│       └── example/
│           └── Main.java
└── out/
```

With this source file:

``` java
package com.example;

public class Main {
    public static void main(String[] args) {
        System.out.println("Hello");
    }
}
```

Compile:

``` bash
javac -d out src/com/example/Main.java
```

Run:

``` bash
java -cp out com.example.Main
```

Important conventions:

-   Package names are conventionally lowercase.
-   Class names use `UpperCamelCase`.
-   Method and variable names use `lowerCamelCase`.
-   Constants are conventionally written in `UPPER_SNAKE_CASE`.
-   A public top-level class is conventionally stored in a source file
    with the same name.
-   Package declarations should correspond to the source directory
    structure in conventional projects.

Java's compiler and launcher can support more arrangements than this,
but following conventional structure makes projects easier to understand
and build.

------------------------------------------------------------------------

## 12. Source-file launch mode

The Java launcher can compile and run a single source file directly:

``` bash
java Main.java
```

This is convenient for small programs and experiments. It does not mean
Java has stopped compiling source code: the launcher performs the
compilation step for you.

For multi-file applications, reusable libraries, dependency management
and production builds, use an explicit compilation workflow or a build
tool such as Maven or Gradle.

------------------------------------------------------------------------

## 13. Common mistakes and misconceptions

1.  **Confusing `PATH` with the classpath.** `PATH` locates executables;
    the classpath locates Java classes and resources.
2.  **Assuming the JRE must be installed separately.** Modern JDK
    distributions normally include a runtime.
3.  **Running `java Main.class`.** For a classpath-based launch, use
    `java Main`.
4.  **Passing a package-qualified class incorrectly.** If the class is
    `com.example.Main`, launch `com.example.Main`.
5.  **Assuming a JAR contains all dependencies.** A regular JAR may
    contain only your application classes and resources.
6.  **Assuming a newer compiler makes newer APIs available to an older
    target.** Use `--release` to constrain the API surface.
7.  **Ignoring multiple JDK installations.** The terminal, IDE and build
    tool may each be configured to use different JDKs.
8.  **Confusing Java source code with bytecode.** `.java` files contain
    source; `.class` files contain JVM bytecode.
9.  **Assuming the JVM always interprets bytecode.** HotSpot can
    JIT-compile frequently executed code.
10. **Assuming Java portability is absolute.** Native libraries,
    filesystem assumptions, OS-specific APIs and runtime-version
    differences can affect portability.

------------------------------------------------------------------------

# Exercises

Complete these exercises in order. Use a terminal for the compilation
and execution tasks, even if you normally use an IDE.

## Exercise 1 --- Inspect your Java installation

1.  Install a JDK 25 distribution.
2.  Configure `JAVA_HOME`.
3.  Add the JDK `bin` directory to `PATH`.
4.  Run `java -version`.
5.  Run `javac -version`.
6.  Locate the executables using `where` on Windows or `which` on
    Linux/macOS.
7.  Explain why `java` and `javac` could report different versions.

**Done when:** you can identify the exact JDK distribution and version
used by your terminal.

## Exercise 2 --- Compile and run manually

1.  Create `Main.java` containing a conventional `main` method.
2.  Compile it with `javac Main.java`.
3.  Inspect the generated `.class` file.
4.  Run it with `java Main`.
5.  Modify the output and compile again.
6.  Delete the class file and verify that launching the class fails
    until it is compiled again.

**Done when:** you can explain the role of the compiler, class file and
launcher.

## Exercise 3 --- Command-line arguments

1.  Create a program that prints every command-line argument.
2.  Run it with at least four arguments.
3.  Include an argument containing spaces.
4.  Add a check for missing arguments.
5.  Convert one argument to an integer and handle invalid input.

Example:

``` bash
java Arguments Alice 25 "Java Developer"
```

**Done when:** you understand that command-line arguments are received
as strings in `String[] args`.

## Exercise 4 --- Packages and output directories

1.  Create a class inside package `com.example`.
2.  Put it in `src/com/example/Main.java`.
3.  Compile it using `javac -d out`.
4.  Inspect the generated directory structure.
5.  Run it using the fully qualified class name.

**Done when:** you can explain the relationship between package names,
class names and generated class-file paths.

## Exercise 5 --- Compile and run with a classpath

1.  Create two packages: `com.example.app` and `com.example.util`.
2.  Put a utility class in the second package.
3.  Import and use it from the application.
4.  Compile both classes into an output directory.
5.  Run the application using `-cp`.
6.  Move the compiled utility class outside the output directory and
    observe the failure.
7.  Restore the directory and run successfully.

**Done when:** you understand how the JVM locates classes.

## Exercise 6 --- Create and execute a JAR

1.  Compile a small application into an output directory.
2.  Create a JAR using `jar`.
3.  Inspect its contents.
4.  Create a manifest containing `Main-Class`.
5.  Package the application with the manifest.
6.  Execute it using `java -jar`.

**Done when:** you can create and run an executable JAR without relying
on your IDE.

## Exercise 7 --- Experiment with JShell

Use `jshell` to:

1.  Declare variables of different primitive types.
2.  Create and manipulate strings.
3.  Define a method.
4.  Create a class.
5.  Inspect the available commands using `/help`.
6.  Exit using `/exit`.

**Done when:** you can use JShell to experiment with Java expressions
without creating a source file.

## Exercise 8 --- Inspect bytecode

1.  Compile a class containing arithmetic operations, a method call and
    a conditional.
2.  Run `javap -c`.
3.  Identify the instructions corresponding to the method call and
    conditional.
4.  Run `javap -p` and inspect the class members.
5.  Run `javap -verbose` and locate the class-file version.

**Done when:** you understand that compiled Java classes contain JVM
instructions rather than native machine code.

## Exercise 9 --- Compare Java release targets

Using a JDK that supports the required releases:

1.  Compile a simple program using `javac --release 21`.
2.  Inspect the class-file version with `javap -verbose`.
3.  Run it using a Java 21 or newer runtime.
4.  Try compiling with `--release 25`.
5.  Explain why an older runtime cannot necessarily execute the newer
    class file.
6.  Explain why `--release 21` does not permit using APIs introduced
    after Java 21.

**Done when:** you understand the distinction between compiler version,
target release and runtime version.

## Exercise 10 --- Run without an IDE

1.  Create a small project with at least three source files in different
    packages.
2.  Compile it manually.
3.  Package it as a JAR.
4.  Run it from a terminal.
5.  Repeat the process from a different working directory.
6.  Document every command required to build and execute it.

**Done when:** you can build and execute a small multi-class Java
application without IDE assistance.

------------------------------------------------------------------------

# Knowledge Checklist

Before moving to Chapter 2, make sure you can answer these questions
without looking them up.

-   [ ] What is the difference between Java, Java SE, JDK, JRE and JVM?
-   [ ] What is bytecode, and why does Java use it?
-   [ ] What happens between compiling a `.java` file and executing a
    `.class` file?
-   [ ] What are class loading, verification, linking and
    initialization?
-   [ ] What is the difference between an interpreter and a JIT
    compiler?
-   [ ] What is the difference between a Java distribution and the
    OpenJDK project?
-   [ ] What does LTS mean?
-   [ ] What is the difference between the JDK version, source level,
    target release and runtime version?
-   [ ] What are `java`, `javac`, `jar`, `jshell` and `javap` used for?
-   [ ] What is the difference between `PATH` and the classpath?
-   [ ] What is the difference between classpath and module path?
-   [ ] What is the purpose of `JAVA_HOME`?
-   [ ] How do you compile a Java program into a separate output
    directory?
-   [ ] How do you run a class inside a package?
-   [ ] How do you create and execute a JAR?
-   [ ] What is the difference between a normal JAR and an executable
    JAR?
-   [ ] How can you inspect Java bytecode?

------------------------------------------------------------------------

# Documentation & Reference Links

Use these as the primary references for this chapter:

1.  [Dev.java --- Getting
    Started](https://dev.java/learn/getting-started/)
2.  [Java Documentation](https://docs.oracle.com/en/java/)
3.  [Java SE 25
    Documentation](https://docs.oracle.com/en/java/javase/25/)
4.  [Java Language Specification, Java SE
    25](https://docs.oracle.com/javase/specs/jls/se25/html/)
5.  [Java Virtual Machine Specification, Java SE
    25](https://docs.oracle.com/javase/specs/jvms/se25/html/)
6.  [Java Launcher
    Documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/java.html)
7.  [Java Compiler
    Documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/javac.html)
8.  [JAR Tool
    Documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jar.html)
9.  [JShell
    Documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/jshell.html)
10. [javap
    Documentation](https://docs.oracle.com/en/java/javase/25/docs/specs/man/javap.html)
11. [OpenJDK](https://openjdk.org/)
12. [Eclipse Temurin](https://adoptium.net/)

## Suggested completion criteria

You should be able to create, compile, inspect, package and run a
multi-class Java application entirely from the command line. You should
also be able to explain the JDK/JVM relationship and the
source-to-bytecode-to-execution lifecycle.

Do not spend too long memorizing every JVM implementation detail yet.
The goal of this chapter is to establish a correct mental model and
become comfortable with the Java development toolchain.
