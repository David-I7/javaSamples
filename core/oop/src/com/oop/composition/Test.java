package com.oop.composition;

import java.util.List;
import java.util.Objects;

public class Test {
    static void main() {
        Child child = new Child();
        child.addAll(1,1,1);
        System.out.println(child.itemCount); // 3
        System.out.println(child.countsAdded); // 6

        Outer outer = new Outer();
        Outer.Inner inner = outer.new Inner();
        Outer.Inner2 inner2 = outer.new Inner2();
        outer.x = 100;
        inner.method();
        inner2.method();
    }
}

class Parent {
    int itemCount = 0;

    public Parent(){}

    public void add(int count){
        try{
            itemCount = Math.addExact(itemCount, count);
        } catch (ArithmeticException e) {
            itemCount = Integer.MAX_VALUE;
        }
    }

    public void addAll(int... counts){
        for (int count : counts) add(count);
    }

    public void removeAll(int... counts){
        for (int count : counts) remove(count);
    }

    public void remove(int count){
        if (itemCount == 0) return;
        if(count > itemCount) count = itemCount;
        itemCount -= count;
    }
}

class Child extends Parent {
    int countsAdded = 0;

    public Child(){}

    @Override
    public void add(int count){
        countsAdded++;
        super.add(count);
    }

    @Override
    public void addAll(int... counts){
        countsAdded += counts.length;
        super.addAll(counts);
    }
}

record Order(String id, List<String> items) {
    public Order {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        items = List.copyOf(items); // defensive immutable copy
    }

    public Order(String id){
        this(id, List.of());
    }
}

class Outer {
    int x = 10;

    class Inner {
        int x = 20;

        void method() {
            System.out.println(x);             // 20
            System.out.println(this.x);        // 20
            System.out.println(Outer.this.x);  // 10
        }
    }

    class Inner2 {

        void method() {
            System.out.println(x); // 10
        }

        void method2() {
            int x = 1000;

            class Inner {
                void print() {
                    System.out.println(x);
                }
            }
            new Inner().print(); // 1000
        }
    }

    static class Inner3 {
        void method(){
            // Fails
            //System.out.println(x);
        }
    }
}