package core.streams.src;

import java.util.List;
import java.util.Map;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Test {
    static void main() {
        var first = List.of("alpha", "beta", "gamma", "teta").stream()
                .peek(s -> System.out.println("filter: " + s))
                .filter(s -> s.length() == 4)
                .peek(s -> System.out.println("map: " + s))
                .map(String::toUpperCase)
                .peek(s -> System.out.println("collect: " + s))
                .limit(1)
                .toList().getFirst();

        List<Integer> parsed = List.of(List.of("10"), List.of("bad", "42")).stream()
                .<Integer>mapMulti((s, downstream) -> {
                    try {
                        for (String str : s) {
                            downstream.accept(Integer.parseInt(str));
                        }
                    } catch (NumberFormatException ignored) {
                        // push nothing
                    }
                })
                .toList();

        String strList  = Stream.of("alpha", "beta", "gamma").collect(Collectors.joining(", ", "[", "]"));
        System.out.println(strList);

        Stream<Employee> employees = Stream.of(
                new Employee("John", "IT", 1000, true),
                new Employee("Jane", "IT", 1200, false),
                new Employee("Jack", "HR", 800, true),
                new Employee("Jill", "HR", 900, true)
        );

        Map<String, Double> avgActiveSalary = employees
                .collect(Collectors.groupingBy(
                        Employee::dept,
                        Collectors.filtering(Employee::active,
                                Collectors.averagingDouble(Employee::salary))
                ));
        System.out.println(avgActiveSalary);

        Collector<String, StringBuilder, String> stringBuilder = Collector.of(
                () -> new StringBuilder(), // supplier
                StringBuilder::append, // accumulator
                StringBuilder::append,                    // combiner
                StringBuilder::toString                  // finisher
        );

        String str = Stream.of("alpha", "beta", "gamma").collect(stringBuilder);
        System.out.println(str);
    }
}

record Employee(String name, String dept, double salary, boolean active) {}
