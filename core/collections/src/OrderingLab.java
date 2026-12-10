import java.math.BigDecimal;
import java.util.*;

public class OrderingLab {
    static void main() {
        var b1 = new BigDecimal("0.1");
        var b2 = new BigDecimal("0.10");
        // Uses hashcode
        LinkedHashSet<BigDecimal> set = new LinkedHashSet<>();
        HashSet<BigDecimal> set2 = new HashSet<>();
        // Uses comparator
        TreeSet<BigDecimal> set3 = new TreeSet<>();
        set.add(b1);
        set.add(b2);
        set2.add(b1);
        set2.add(b2);
        set3.add(b1);
        set3.add(b2);
        System.out.println(set);
        System.out.println(set2);
        System.out.println(set3);

        TreeSet<Integer> rangeSet = new TreeSet<>();
        for (int i = 0; i < 100; i++) {
            rangeSet.add(i);
        }
        System.out.println(rangeSet.subSet(10, 20));

        TreeMap<Integer,String> map = new TreeMap<>();
        map.put(100, "One hundred");
        map.put(200, "Two hundred");
        map.put(350, "Three hundred fifty");
        map.put(500, "Five hundred" );
        map.put(700, "Seven hundred");

        System.out.println(map.floorEntry(360));
        System.out.println(map.ceilingEntry(360));
        System.out.println(map.subMap(200,true,500,false));

        PriorityQueue<Integer> queue = new PriorityQueue<>(List.of(50,10,40,20,30));
        for (var it : queue)
            System.out.println(it);

        while(!queue.isEmpty())
            System.out.println(queue.poll());

        PriorityQueue<MutableJob> jobQueue = new PriorityQueue<>();
        var mutatedJob = new MutableJob("Job2", 20);
        jobQueue.add(new MutableJob("Job1", 10));
        jobQueue.add(mutatedJob);
        jobQueue.add(new MutableJob("Job3", 30));
        System.out.println(jobQueue);
        mutatedJob.setPriority(50);
        // Doesn't trigger reordering
        System.out.println(jobQueue);
    }
}

class MutableJob implements Comparable<MutableJob>{
    String name;
    int priority;

    public MutableJob(String name, int priority) {
        this.name = name;
        this.priority = priority;
    }

    public void setName(String name) {
        this.name = name;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    @Override
    public int compareTo(MutableJob o) {
        return Integer.compare(this.priority, o.priority);
    }

    @Override
    public String toString() {
        return name + " " + priority;
    }
}
