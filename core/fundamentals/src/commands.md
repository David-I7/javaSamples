## Creating an executable jar with no additional libraries (has a main class in the mainfest file)

```bash
    javac --sourcepath srcSimple -d outSimple src/main/java/com/example/Main.java.java
```

```bash
    java -cp outSimple com.example.Main.java
```

```bash
    jar --create --file outSimple.jar --main-class com.example.Main.java  -C outSimple .
```

Java automatically adds this jar to the classpath.

```bash
    java -jar outSimple.jar
```

```bash
    jar -xf outSimple.jar -C extractedSimple
```

## Create an executable jar with additional libraries (has a main class in the mainfest file)

### Create math library

```bash
    javac -sourcepath math -d mathlib math/src/com/example/Math.java
```

```bash
    jar --create --file math.jar -C mathlib .
```

```bash
    jar -xf math.jar -C extractedMathLib
```

### Create executable jar without classpath

```bash
    javac --source-path srcRegular -cp "math.jar" -d outRegular srcRegular/com/regular/Main.java.java
```

```bash
    java -cp "math.jar;outRegular.jar" com.regular.Main.java
```

```bash
    jar --create --file outRegular.jar --main-class com.regular.Main.java -C outRegular .
```

```bash
    jar -xf outRegular.jar -C extractedRegular
```

### Create executable jar with classpath

```bash
    jar cfm outRegular.jar srcRegular/manifest.txt -C outRegular .
```

```bash
    java -jar outRegular.jar
```

## Create a fat jar

```bash
    javac --source-path srcFat -cp "math.jar" -d outFat srcFat/com/fat/Main.java.jav
```

```bash
    mkdir allExtractedJars
    cp -r outFat/* allExtractedJars
    cp -r extractedMathLib/com/* allExtractedJars/com
```

```bash
    jar --create --file uber.jar --main-class com.fat.Main.java -C allExtractedJars .
    java -jar uber.jar
```