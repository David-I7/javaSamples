import java.util.*;

public class HashingLab {
    static void main() {
        Map<MutableKey, String> map = new HashMap<>();
        MutableKey key1 = new MutableKey();
        map.put(key1, "value1");
        System.out.println(map.get(key1)); // Output: value1
        key1.setKey("newKey");
        System.out.println(map.get(key1)); // Output: null
        System.out.println(map.size()); // Output: 1

        Map<StaticHashcode,Object> map2 = new HashMap<>();
        List<StaticHashcode> list = new ArrayList<>();
        Map<ObjectHashcode,Object> map3 = new HashMap<>();
        List<ObjectHashcode> list3 = new ArrayList<>();
        for (int i = 0; i < 20_000; i++) {
            list.add(new StaticHashcode());
            list3.add(new ObjectHashcode());
            map2.put(list.getLast(), new Object());
            map3.put(list3.getLast(), new Object());
        }

        var start = System.nanoTime();
        for (int i = 0; i < 20_000; i++) {
            map2.get(list.get(i));
        }
        System.out.println("Time taken for HashMap: " + (System.nanoTime() - start) / 1000000 + " ms");

        start = System.nanoTime();
        for (int i = 0; i < 20_000; i++) {
            map3.get(list3.get(i));
        }
        System.out.println("Time taken for HashMap: " + (System.nanoTime() - start) / 1000000 + " ms");
    }
}

class StaticHashcode {
    @Override
    public int hashCode() {
        return 42;
    }
}

class ObjectHashcode {

}

class MutableKey{
    String key;

    public void setKey(String key) {
        this.key = key;
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(key);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MutableKey that = (MutableKey) o;
        return key.equals(that.key);
    }
}


