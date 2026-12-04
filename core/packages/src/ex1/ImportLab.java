package ex1;

import module java.base;
import module java.sql;
import java.util.Date;
import static java.lang.Math.*;

public class ImportLab {
    static void main() {
        List<Integer> list = List.of(1,2,3);
        Path p = Paths.get(".");
        System.out.println(list);
        Date d = new Date();
        System.out.println(d);

        System.out.println(max(3,9));
    }
}
