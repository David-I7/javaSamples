import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;


public class TypeTokenLab {
    static void main() {
        TypedRegistry registry = new TypedRegistry(new HashMap<>());
        registry.put(String.class, "Hello");
        registry.put(Integer.class, 42);
        registry.put(Double.class, null);

        String str = registry.get(String.class);
        Integer num = registry.get(Integer.class);
        Double dbl = registry.get(Double.class);

        System.out.println("String: " + str);
        System.out.println("Integer: " + num);
        System.out.println("Double: " + dbl);

        TypeToken<List<String>> token = new TypeToken<List<String>>() {};
        System.out.println("Type: " + token.type());
        TypeToken<Map<String,List<Integer>>> mapTypeToken = new TypeToken<Map<String, List<Integer>>>() {};
        System.out.println("Type: " + mapTypeToken.type());
    }
}

class TypedRegistry{
    private final Map<Class<?>,Object> registry;

    public TypedRegistry(Map<Class<?>, Object> registry) {
        this.registry = registry;
    }

    public <T> void put(Class<T> type, T instance){
        registry.put(Objects.requireNonNull(type),instance);
    }

    public <T> T get(Class<T> type){
        return type.cast(registry.get(type));
    }
}

abstract class TypeToken<T> {
    private final Type type;

    protected TypeToken() {
        Type superclass = getClass().getGenericSuperclass();

        if (!(superclass instanceof ParameterizedType parameterizedType)) {
            throw new IllegalStateException(
                    "Missing generic type information"
            );
        }

        this.type = parameterizedType.getActualTypeArguments()[0];
    }

    public Type type() {
        return type;
    }
}