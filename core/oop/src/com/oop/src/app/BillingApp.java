package com.oop.src.app;

//import com.oop.src.billing.FlatDiscountPolicy; Fails to compile
import com.oop.src.billing.BillingEvent;
import com.oop.src.billing.PricingPolicy;

public class BillingApp {
    static void main() {
        PricingPolicy policy = PricingPolicy.flatDiscount(100);
        long baseCents = 1000;
        long discountedCents = policy.applyCents(baseCents);
        System.out.println("Base price: " + policy.describe(baseCents));
        System.out.println("Discounted price: " + policy.describe(discountedCents));

        // FlatDiscountPolicy flatPolicy = new FlatDiscountPolicy(200);
        BillingEvent event = new BillingEvent();
        System.out.println(event.marker());
    }
}
