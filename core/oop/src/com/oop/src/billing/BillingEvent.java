package com.oop.src.billing;

interface Auditable {
    default String marker(){
        return "Auditable";
    }
}

interface Traceable{
    default String marker(){
        return "Traceable";
    }
}

public class BillingEvent implements Auditable, Traceable {
    @Override
    public String marker() {
        return Auditable.super.marker() + " " + Traceable.super.marker();
    }
}
