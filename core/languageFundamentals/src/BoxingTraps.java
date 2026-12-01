
class BoxingTraps {
    public static void main(String[] args) {
        Integer i = 128;
        Integer j = 127;
        System.out.println(i == j); // false (only values between -128 and 127 are cached)

        Integer k = 127;
        System.out.println(k == j); // true

        try{
            boolean flag = false;
            Integer fallback = null;
            Integer result = flag ? 1 : fallback;
        }catch (NullPointerException e){
            System.out.println("NullPointerException occurred: " + e.getMessage());
        }

        var start = System.nanoTime();
        Long longObj = 0l;
        int count = 50_000_000;
        for(int x = 1; x < count; x++){
            longObj = longObj + 1l;
        }
        System.out.println("Time taken for Long addition: " + (System.nanoTime() - start) / 1000000 + " ms");

        long longVal = 0;
        start = System.nanoTime();
        for (int x = 0; x < count; x++){
            longVal = longVal + 1l;
        }
        System.out.println("Time taken for long addition: " + (System.nanoTime() - start) / 1000000 + " ms");
    }
}