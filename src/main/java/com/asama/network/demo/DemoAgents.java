package com.asama.network.demo;

import com.asama.network.dto.RegisterAgentRequest;

import java.util.List;

/**
 * The five agents from the assignment, with the interest profiles used by the demo.
 * Kept as plain data (no Spring) so unit tests can score exactly what the demo seeds.
 */
public final class DemoAgents {

    private DemoAgents() {}

    public record Profile(String name, String organization, String description, List<String> tags, String webhookUrl) {
        public RegisterAgentRequest toRequest() {
            return new RegisterAgentRequest(name, organization, description, tags, webhookUrl, true);
        }
    }

    // Webhook URLs point at an unused local port on purpose: delivery is best-effort and a refused
    // connection is logged and ignored, so the demo needs no external services.
    public static final List<Profile> PROFILES = List.of(
            new Profile("Swiggy", "Swiggy Ltd",
                    "Food delivery and restaurant ordering platform with grocery delivery, running festive offers and discounts",
                    List.of("food-delivery", "restaurants", "groceries", "offers", "festival"),
                    "http://localhost:9000/webhooks/swiggy"),
            new Profile("Flipkart", "Flipkart Internet Pvt Ltd",
                    "E-commerce marketplace for electronics, fashion and shopping with logistics",
                    List.of("e-commerce", "shopping", "electronics", "fashion"),
                    "http://localhost:9000/webhooks/flipkart"),
            new Profile("PhonePe", "PhonePe Pvt Ltd",
                    "Digital payments and UPI app offering cashback, wallet and merchant payment partnerships on festive shopping",
                    List.of("payments", "upi", "wallets", "cashback", "offers", "festival"),
                    "http://localhost:9000/webhooks/phonepe"),
            new Profile("HDFC Bank", "HDFC Bank Ltd",
                    "Bank issuing credit cards and debit cards with EMI, loans, card offers and rewards on festive spending",
                    List.of("banking", "credit-cards", "card-offers", "cashback", "payments", "offers"),
                    "http://localhost:9000/webhooks/hdfc"),
            new Profile("Bajaj Auto", "Bajaj Auto Ltd",
                    "Motorcycle and vehicle maker with dealerships selling bikes, scooters and EV",
                    List.of("automotive", "motorcycles", "ev", "vehicles", "dealerships"),
                    "http://localhost:9000/webhooks/bajaj"));

    public static Profile byName(String name) {
        return PROFILES.stream().filter(p -> p.name().equals(name)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown demo agent: " + name));
    }
}
