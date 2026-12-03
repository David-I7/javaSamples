package com.oop;

public class InitLab {
    static void main() {
        Child child = new Child();
        try {
            BoundedBox box = new BoundedBox(-10);
        } catch (IllegalArgumentException e) {
            System.out.println("Caught exception: " + e.getMessage());
        }
    }
}

class Parent{
    static int x = 10;

    static {
        System.out.println("Parent static block");
        System.out.println("Parent static variable x = " + x);
    }

    int y = 20;

    {
        System.out.println("Parent instance block");
        System.out.println("Parent instance variable y = " + y);
    }

    public Parent(){
        System.out.println("Parent constructor");
        describe();
    }

    public void describe(){
        System.out.println("Parent method");
    }
}

class Child extends Parent{
    static int x = 30;

    static {
        System.out.println("Child static block");
        System.out.println("Child static variable x = " + x);
    }

    int y = 40;
    private String name;

    {
        System.out.println("Child instance block");
        System.out.println("Child instance variable y = " + y);
    }

    public Child(){
        System.out.println("Child constructor");
        name = "Child";
    }

    public void describe(){
        System.out.println(name);
    }
}

class BoundedBox extends NumberBox{
        public BoundedBox(int value){
            if (value < 0){
                throw new IllegalArgumentException("Value cannot be negative");
            }
            System.out.println("BoundedBox constructor called with value: " + value);
            super(value);
        }
}

class NumberBox{
    int value;

    public NumberBox(int value){
        System.out.println("NumberBox constructor called with value: " + value);
        this.value = value;
    }
}