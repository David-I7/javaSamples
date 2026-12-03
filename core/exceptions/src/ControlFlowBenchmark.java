import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

public class ControlFlowBenchmark {
    static void main() {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < 1_000_000; i++) {
            if (i % 2 == 0) {
                list.add(String.valueOf("not-a-number"));
            }else list.add(String.valueOf(i));
        }

        parseWithException("123");
        parseWithPrecheck("123");

        long start = System.currentTimeMillis();
        for (String raw : list) {
            parseWithException(raw);
        }
        long end = System.currentTimeMillis();
        System.out.println("parseWithException: " + (end - start) + " ms");

        start = System.currentTimeMillis();
        for (String raw : list) {
            parseWithPrecheck(raw);
        }
        end = System.currentTimeMillis();
        System.out.println("parseWithPrecheck: " + (end - start) + " ms");
    }

    static ParseResult parseWithException(String raw) {
        try{
           return new Ok(Integer.parseInt(raw));
        } catch (NumberFormatException e) {
            return new Invalid(raw);
        }
    }

    static Pattern digitRegex = Pattern.compile("\\d+");

    static ParseResult parseWithPrecheck(String raw) {
        if(digitRegex.matcher(raw).matches()){
            return new Ok(Integer.parseInt(raw));
        }else{
            return new Invalid(raw);
        }
    }
}

sealed interface ParseResult permits Ok, Invalid{}

record Ok(int value) implements ParseResult{

}

record Invalid(String raw) implements ParseResult{}


