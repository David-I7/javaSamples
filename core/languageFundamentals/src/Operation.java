enum Operation{
    ADD('+'){
        @Override
        public double apply(double a, double b){
            return a+b;
        }

        @Override
        public double applyAll(double first, double... rest) {
            System.out.println(rest);
            if(rest == null || rest.length == 0) return first;

            double res = first;
            for(double d:rest) res+=d;
            return res;
        }
    },
    SUBTRACT('-'){
        @Override
        public double apply(double a, double b){
            return a-b;
        }

        @Override
        public double applyAll(double first, double... rest) {
            if(rest == null || rest.length == 0) return first;

            double res = first;
            for(double d:rest) res-=d;
            return res;
        }
    },
    MULTIPLY('*'){
        @Override
        public double apply(double a, double b){
            return a*b;
        }

        @Override
        public double applyAll(double first, double... rest) {
            if(rest == null || rest.length == 0) return first;

            double res = first;
            for(double d:rest) res*=d;
            return res;
        }
    },
    DIVIDE('/'){
        @Override
        public double apply(double a, double b){
            if(b == 0) throw new IllegalArgumentException("Division by zero is not allowed.");
            return a/b;
        }

        @Override
        public double applyAll(double first, double... rest) {
            if(rest == null || rest.length == 0) return first;
            if (first == 0) return 0;

            double res = first;
            for(double d:rest) {
                if (d == 0) throw new IllegalArgumentException("Division by zero is not allowed.");
                res/=d;
            };
            return res;
        }
    };

    private final char symbol;
    public final int instanceVariable = 10;
    public static final int classVariable = 20;

    Operation(char symbol){
        this.symbol=symbol;
    }

    public char getSymbol(){
        return symbol;
    }

    public abstract double apply(double a, double b);

    public static Operation fromSymbol(char symbol) throws IllegalArgumentException{
        return switch(symbol){
            case '+' -> ADD;
            case '-'-> SUBTRACT;
            case '*'-> MULTIPLY;
            case '/'-> DIVIDE;
            default -> throw new IllegalArgumentException("Invalid symbol: "+symbol);
        };
    }

    public abstract double applyAll(double first,double... rest) throws IllegalArgumentException;

    public static void main(String[] args) throws IllegalArgumentException {
        System.out.println(Operation.ADD.apply(2, 3)); // 5.0
        System.out.println(Operation.ADD.applyAll(2, 3, 4, 5)); // 14.0
        System.out.println(Operation.fromSymbol('+'));
        System.out.println(Operation.classVariable);
        System.out.println(Operation.ADD.instanceVariable);
        System.out.println(Operation.ADD.applyAll(0,null));
        System.out.println(Operation.ADD.applyAll(0));
    }
}
