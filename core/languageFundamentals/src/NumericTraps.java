import java.math.BigDecimal;

class NumericTraps {
    public static void main(String[] args) {
        byte b = 120;
        // Fails with a compile-time error
        // b = b + 20;

        // Does not fail
        b+=20;
        System.out.println(b);

        // Integer
        int minValue = Integer.MAX_VALUE + 1;
        System.out.println(minValue);

        try {
            Math.addExact(Integer.MAX_VALUE, 1);
        }catch(ArithmeticException e) {
            System.out.println("Overflow occurred: " + e.getMessage());
        }

        // Big Decimal
        BigDecimal bd = new BigDecimal("0.1");
        bd = bd.add(new BigDecimal("0.2"));
        System.out.println(bd);
    }
}