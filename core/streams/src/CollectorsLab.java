import java.util.Arrays;
import java.util.stream.Collector;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class CollectorsLab {
    private static final Order[] ORDERS = {
            new Order("John", "Electronics", 150, true),
            new Order("John", "Electronics", 100, false),
            new Order("John", "Clothing", 300, false),
            new Order("Jane", "Clothing", 200, false),
            new Order("Jane", "Electronics", 250, false),
            new Order("Jack", "Electronics", 120, true),
            new Order("Jack", "Clothing", 220, true),
    };
    static void main() {
        var totalNonRefundedCents = Arrays.stream(ORDERS)
                .reduce(0, (sum, order) -> sum + (order.refunded() ? 0 : order.cents()), Integer::sum);

        var totalNonRefundedCents2 = Arrays.stream(ORDERS)
                .filter(order -> !order.refunded())
                .mapToInt(Order::cents)
                .reduce(0, Integer::sum);

        System.out.println(totalNonRefundedCents);
        //System.out.println(totalNonRefundedCents2);

        var totalPerCustomer = Arrays.stream(ORDERS)
                .filter(order -> !order.refunded())
                .collect(Collectors.groupingBy(Order::customer,Collectors.summingInt(Order::cents)));

        var totalPerCustomer2 = Arrays.stream(ORDERS)
                .collect(Collectors.filtering(order -> !order.refunded(), Collectors.groupingBy(Order::customer,Collectors.summingInt(Order::cents))));

        System.out.println(totalPerCustomer);
        System.out.println(totalPerCustomer2);

        var report = Arrays.stream(ORDERS)
                .collect(Collectors.teeing(
                        Collectors.filtering(order -> !order.refunded(), Collectors.summingInt(Order::cents)),
                        Collectors.filtering(order -> order.refunded(), Collectors.counting()),
                        Report::new
                ));
        System.out.println(report);
    }
}

record Order(String customer, String category,int cents, boolean refunded){}
record Report(int revenueCents, long refundedCount) {}