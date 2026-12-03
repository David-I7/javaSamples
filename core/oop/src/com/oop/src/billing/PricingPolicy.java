package com.oop.src.billing;

public interface PricingPolicy {
    long applyCents(long baseCents);

    default String describe(long baseCents){
        return formatCents(baseCents);
    }

    private String formatCents(long discountCents){
        return String.format("$%.2f", discountCents/100.0);
    }

    static PricingPolicy flatDiscount(long discountCents){
        return new FlatDiscountPolicy(discountCents);
    }
}

class FlatDiscountPolicy implements PricingPolicy{

    private final long discountCents;

    FlatDiscountPolicy(long discountCents) {
        this.discountCents = discountCents;
    }

    @Override
    public long applyCents(long baseCents) {
        return Math.max(baseCents - discountCents,0);
    }
}
