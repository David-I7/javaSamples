import java.util.Comparator;
import java.util.List;

public class PipelineLab {
    static void main() {
        var list = List.of(List.of("ada", "al"), List.of("grace", "linus", "al"));
        var res = list.stream()
                .flatMap(List::stream)
                .distinct()
                .peek(System.out::println)
                .filter(s -> s.length() > 3)
                .map(String::toUpperCase)
                .sorted()
                .toList();
        System.out.println(res);

        var list2 = List.of("a", "bb", "ccc", "dddd", "eeeee");
        var res2 = list2.stream()
                .peek(System.out::println)
                .filter(s -> s.length() >= 3)
                .map(String::toUpperCase)
                .sorted(Comparator.reverseOrder())
                .peek(System.out::println)
                .findFirst();

        System.out.println(res2);

        var list3 = List.of("10", "x", "25", "-4", "7");
        var res3 = list3.stream()
                .mapMultiToInt((str,downstream) -> {
                    try {
                        downstream.accept(Integer.parseInt(str));
                    }catch (NumberFormatException ignored) {}
                })
                .summaryStatistics();
        System.out.println(res3);
    }
}
