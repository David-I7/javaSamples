package com.demo.inspector;

import com.demo.vault.Vault;

public class Main {
    public static void main(String[] args) throws ReflectiveOperationException {
        var vault = new Vault();
        var field = vault.getClass().getDeclaredField("code");
        field.setAccessible(true);
        System.out.println(field.get(vault));
    }
}
