import java.util.ArrayList;
import java.util.List;

public class VarargsLab {

    static void main() {
        try{
            pollute(List.of("Hello"), List.of("World"));
        }catch (ClassCastException e) {
            System.out.println(e.getMessage());
        }

        List<Number> numbers = concat(List.of(1,2,3), List.of(4.5,6.7,8.9));
        System.out.println(numbers);

    }

    @SafeVarargs static <T> List<T> concat(List<? extends T>... lists){
        List<T> result = new ArrayList<>();
        for (List<? extends T> list : lists) {
            result.addAll(list);
        }
        return result;
    }

    public <T> void bad(T... items) {}

    static <T> List<Object> produce(List<? super T>... lists){
        List<Object> result = new ArrayList<>();
        for (List<? super T> list : lists) {
            result.addAll(list);
        }
        return result;
    }

    static void pollute(List<String>... lists){
        Object[] arr = lists;
        arr[0] = List.of(42);
        String first = lists[0].getFirst();
    }
}
