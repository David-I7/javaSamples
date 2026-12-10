import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

public class LambdaOptionalLab {
    static void main() {
        Predicate<String> notBlank = Predicate.not(String::isBlank);
        Predicate<String> maxFiveChars = Predicate.not(s -> s.length() > 5);
        Predicate<String> notBlankAndMaxFiveChars = notBlank.and(maxFiveChars);

        System.out.println(notBlankAndMaxFiveChars.test("Hello")); // true
        System.out.println(notBlankAndMaxFiveChars.test("")); // false
        System.out.println(notBlankAndMaxFiveChars.test("Hello World")); // false

        Function<String,String> trim = String::trim;
        Function<String,Integer> length = String::length;
        Function<String,Integer> trimAndLength = trim.andThen(length);

        System.out.println(trimAndLength.apply("  Hello  ")); // 5

        System.out.println(nonCapturing().equals(nonCapturing()));
        System.out.println(capturing("tag").equals(capturing("tag")));

        Optional.of("present").orElse(expensiveDefault());
        Optional.of("present").orElseGet(LambdaOptionalLab::expensiveDefault);

        List<Optional<String>> optionalList = List.of(
            Optional.of("one"),
            Optional.empty(),
            Optional.of("three")
        );

        List<String> strings = optionalList.stream().flatMap(Optional::stream).toList();
        System.out.println(strings);
    }

    static Runnable nonCapturing() {
        return () -> {};
    }

    static Runnable capturing(String tag) {
        return () -> {if (tag != null) {System.out.println(tag);}};
    }

    static String expensiveDefault(){
        System.out.println("Computing expensive default value");
        return "fallback";
    }
}
