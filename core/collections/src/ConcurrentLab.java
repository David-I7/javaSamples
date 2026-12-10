import java.util.concurrent.ConcurrentHashMap;

public class ConcurrentLab {
    static void main() {
        nonAtomic();
        atomic();
    }

    public static void nonAtomic(){
        ConcurrentHashMap<String, Integer> map = new ConcurrentHashMap<>();
        for (int i = 0; i < 10; i++) {
            map.put(String.valueOf(i), 0);
        }

        Thread[] threads = new Thread[8];
        for (int i = 0; i < 8; i++) {
            Thread t = new Thread(() -> {
                for (int j = 0; j < 100_000; j++) {
                    int val = j % 10;
                    String strVal = String.valueOf(val);
                    map.put(strVal, map.get(strVal) + 1);
                }
            });
            t.start();
            threads[i] = t;
        }
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        System.out.println(map.reduceEntriesToInt(1, (entry) -> entry.getValue(), 0, Integer::sum));
    }

    public static void atomic(){
        ConcurrentHashMap<String, Integer> map = new ConcurrentHashMap<>();
        for (int i = 0; i < 10; i++) {
            map.put(String.valueOf(i), 0);
        }

        Thread[] threads = new Thread[8];
        for (int i = 0; i < 8; i++) {
            Thread t = new Thread(() -> {
                for (int j = 0; j < 100_000; j++) {
                    int val = j % 10;
                    String strVal = String.valueOf(val);
                    map.compute(strVal, (k, v) ->  v + 1);
                }
            });
            t.start();
            threads[i] = t;
        }
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }

        System.out.println(map.reduceEntriesToInt(1, (entry) -> entry.getValue(), 0, Integer::sum));
    }
}
