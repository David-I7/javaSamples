import java.util.ArrayList;
import java.util.List;

public class WildcardLab {
    static void main() {
        Integer[] intArray = new Integer[]{1,2,3};
        Object[] objectArray = intArray;
        try{
            objectArray[0] = 3;
            objectArray[0] = "1"; //produces ArrayStoreException (runtime exception)
        } catch (ArrayStoreException e) {
            System.out.println("Caught ArrayStoreException: " + e.getMessage());
        }

        List<Integer> intList = new ArrayList<>(List.of(1,2,3));
        // Doesn't work because of type invariance
        // List<Object> objectList = intList

        // Raw list type
        List numberList = new ArrayList(intList);
        numberList.add("4");
        System.out.println("numberList: " + numberList);

        // Can only read from the list because
        // It can be List<Integer> or List<Double>
        List<? extends Number> numberList2 = new ArrayList<>(intList);
        // Fails at runtime
        // numberList2.add(2.0);
        var n = numberList2.get(0);

        // Can only write to the list types that are Number or its subclasses
        // Can read Object safely without casting
        List<? super Number> numberList3 = new ArrayList<>(intList);
        numberList3.add(2.0);
        Integer myInt = (Integer)numberList3.get(0);
        var myObject = numberList3.get(0);

        copyAll(new ArrayList<Number>(), intList);

        // Fails
        // copyAll(new ArrayList<Integer>(), new ArrayList<Number>());
        // copyAll(new ArrayList<Integer>(),List.<Object>of());
        // copyAll(new ArrayList<String>(), List.<CharSequence>of());
    }

    static <T> void copyAll(List<? super T> dest, List<? extends T> source){
        for (T t : source) {
            dest.add(t);
        }
    }

    static void swap(List<?> list, int i, int j){
        // Fails
        //list.set(i, list.set(j, list.get(i)));
        swapHelper(list, i, j);
    }

    static <T> void swapHelper(List<T> list, int i, int j){
        list.set(i, list.set(j, list.get(i)));
    }
}
