package com.example;

import com.example.lib.Math;

public class Main {
    public static void main(String[] args) {
        System.out.println("Hello, World!");
        System.out.println("Sum: " + Math.add(5, 3));
        System.out.println("Difference: " + Math.subtract(5, 3));
        System.out.println("Product: " + Math.multiply(5, 3));
        System.out.println("Quotient: " + Math.divide(5, 3));
    }
}