package com.oop;

import java.util.HashMap;
import java.util.Map;

public class ContractLab {
    static void main() {
        BrokenKey key1 = new BrokenKey("1234567890");
        BrokenKey key2 = new BrokenKey("1234567890");
        System.out.println("brokenKey1.equals(brokenKey2): " + key1.equals(key2));
        System.out.println("brokenKey1.hashCode(): " + key1.hashCode());
        System.out.println("brokenKey2.hashCode(): " + key2.hashCode());

        MutableKey key3 = new MutableKey("1234567890");
        Map<MutableKey, String> map = new HashMap<>();
        map.put(key3, "value1");
        System.out.println("map.get(key3): " + map.get(key3));
        key3.setCode("0987654321");
        System.out.println("After changing key3's code:");
        System.out.println("map.get(key3): " + map.get(key3));

    }
}

class BrokenKey{
    private String code;

    public BrokenKey(String code){
        this.code = code;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof BrokenKey other)) return false;
        if (other.getClass() != this.getClass()) return false;
        return this.code.equals(other.code);
    }
}

class MutableKey{
    private String code;

    public MutableKey(String code){
        this.code = code;
    }

    public void setCode(String code){
        this.code = code;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof MutableKey other)) return false;
        if (other.getClass() != this.getClass()) return false;
        return this.code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }
}

class CorrectKey{
    private final String code;

    public CorrectKey(String code){
        this.code = code;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof CorrectKey other)) return false;
        if (other.getClass() != this.getClass()) return false;
        return this.code.equals(other.code);
    }

    @Override
    public int hashCode() {
        return code.hashCode();
    }
}

