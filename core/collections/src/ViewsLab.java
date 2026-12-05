import java.util.ArrayList;
import java.util.ConcurrentModificationException;
import java.util.List;
import java.util.TreeSet;

public class ViewsLab {
    static void main() {
        ArrayList<String> list = new ArrayList<>(List.of("a","b","c","d","e"));
        var rev = list.reversed();
        rev.addFirst("z");
        System.out.println(rev);
        System.out.println(list);

        var sub = list.subList(1,4);
        sub.clear();
        System.out.println(list);

        sub = list.subList(0,2);
        list.add("x");
        try{
            sub.size();
        }catch (ConcurrentModificationException e){
            System.out.println(e);
        }

        try{
            TreeSet<String> set = new TreeSet<>(list);
            set.addFirst("z");
        }catch (UnsupportedOperationException e){
            System.out.println(e);
        }
    }
}
