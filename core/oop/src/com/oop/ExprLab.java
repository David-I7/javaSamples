package com.oop;

public class ExprLab {
    static void main() {
        Lit literal1 = new Lit(10.0);
        Lit literal2 = new Lit(-20.0);
        Neg negated = new Neg(literal2);
        Add addition = new Add(literal1, negated);
        Mul multiplication = new Mul(addition, literal1);
        System.out.println(format(new Neg(multiplication)));
        System.out.println(eval(multiplication));
    }

    static double eval(Expr expr) {
        return switch (expr) {
            case Lit lit -> lit.value();
            case Add add -> eval(add.left()) + eval(add.right());
            case Mul mul -> eval(mul.left()) * eval(mul.right());
            case Neg neg -> -eval(neg.expr());
        };
    }

    static String format(Expr expr){
        return switch (expr) {
            case Lit lit -> String.format("%.2f", lit.value());
            case Add add -> "(" + format(add.left()) + " + " + format(add.right()) + ")";
            case Mul mul -> "(" + format(mul.left()) + " * " + format(mul.right()) + ")";
            case Neg neg -> {
                yield switch (neg.expr()){
                    case Lit l -> String.format("%.2f", -l.value());
                    case Add a -> String.format("(-(%s))", format(a));
                    case Mul m -> String.format("(-(%s))", format(m));
                    case Neg n -> format(n.expr());
                };
            }
        };
    }
}

sealed interface Expr permits Lit,Add,Mul,Neg{}

record Lit(double value) implements Expr{
    Lit{
        if (Double.isNaN(value) || Double.isInfinite(value)) throw new IllegalArgumentException("NaN is not a valid literal value");
    }
}
record Add(Expr left, Expr right) implements Expr{
   Add{
       if (left == null || right == null) throw new IllegalArgumentException("Operands cannot be null");
   }
}
record Mul(Expr left, Expr right) implements Expr{
    Mul{
        if (left == null || right == null) throw new IllegalArgumentException("Operands cannot be null");
    }
}
record Neg(Expr expr) implements Expr{
    Neg{
        if (expr == null) throw new IllegalArgumentException("Operand cannot be null");
    }
}
