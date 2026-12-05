import java.time.LocalDate;
import java.util.List;

public class BoundsLab {
    static <T extends Comparable<T>> T maxStrict(List<T> items){
        if (items.isEmpty()) return null;

        T max = items.get(0);
        for (T item : items) {
            if (item.compareTo(max) > 0) max = item;
        }
        return max;
    }

    static <T extends Comparable<? super T>> T max(List<T> items){
        if (items.isEmpty()) return null;

        T max = items.get(0);
        for (T item : items) {
            if (item.compareTo(max) > 0) max = item;
        }
        return max;
    }

    public static void main() {
        var datesList = List.of(LocalDate.of(2025,1,1),LocalDate.of(2026,1,1));
        //var maxDate = maxStrict(datesList); failes to compile because LocalDate is not Comparable<LocalDate> but Comparable<? super LocalDate> => Comparable<ChronoLocalDate>
        System.out.println(max(datesList));

        User user = User.builder()
                .name("John")
                .age(25)
                .build();
    }
}

abstract class BaseBuilder<B extends BaseBuilder<B>> {
    protected String name;

    public B name(String name) {
        this.name = name;
        return self();
    }

    protected abstract B self();
}

final class UserBuilder extends BaseBuilder<UserBuilder> {

    private int age;

    public UserBuilder age(int age){
        this.age = age;
        return this;
    }

    @Override
    protected UserBuilder self() {
        return this;
    }

    public User build(){
        return new User(name,age);
    }
}

final class User {
    private final String name;
    private final int age;

    User(String name, int age) {
        this.name = name;
        this.age = age;
    }

    public int getAge() {
        return age;
    }

    public String getName() {
        return name;
    }

    public static UserBuilder builder(){
        return new UserBuilder();
    }
}
