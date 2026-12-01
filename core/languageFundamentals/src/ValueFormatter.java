
class ValueFormatter {
    public static void main() {
        System.out.println(format(null));
        System.out.println(format(""));
        System.out.println(format("Hello World"));
        System.out.println(format(42));
        System.out.println(format(-42));
        System.out.println(format(3.14159));
        System.out.println(format(Double.NaN));
        System.out.println(format(Double.POSITIVE_INFINITY));
        System.out.println(format(new int[]{1, 2, 3}));
        System.out.println(format(new Object()));
    }

    public static String format(Object input) {
        return switch (input) {
            case null -> "<null>";
            case String s -> {
                if (s.isEmpty()) {
                    yield "<blank>";
                }
                yield "str(" + s.length() + "): " + s.trim();
            }
            case Integer i -> {
                if (i < 0){
                    yield "neg: " + i;
                }else yield "int: " + i;
            }
            case Double d -> {
              if (d.isNaN() || d.isInfinite()) yield "non-finite double";
              yield String.format("%.2f", d);
            }
            case int[] arr -> "int[" + arr.length + "]";
            default -> "other(" + input.getClass().getSimpleName() + ")";
        };
    }
}