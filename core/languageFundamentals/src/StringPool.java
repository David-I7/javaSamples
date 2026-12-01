
class StringPool {
    public static void main(String[] args) {
        String s1 = "Hello";
        String s2 = "Hello";
        System.out.println(s1 == s2); // true

        String s3 = "He" + "llo";
        System.out.println(s1 == s3); // true

        String s4 = "He";
        String s5 = s4 + "llo";
        System.out.println(s3 == s5); // false

        final String s6 = "He";
        String s7 = s6 + "llo";
        System.out.println(s3 == s7); // true

        var start = System.nanoTime();
        int count = 50_000;
        String s8 = "";
        for (int i = 0; i < count; i++) {
            s8 += i;
        }
        System.out.println("Time taken for String concatenation: " + (System.nanoTime() - start) / 1000000 + " ms");

        start = System.nanoTime();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(i);
        }
        System.out.println("Time taken for StringBuilder: " + (System.nanoTime() - start) / 1000000 + " ms");
    }
}