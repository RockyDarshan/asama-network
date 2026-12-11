package com.asama.network.routing;

import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** STEP 2 PLACEHOLDER (delete in Step 3): hashed bag-of-words vector + tiny keyword tag extractor. */
@Component
public class StubEmbeddingProvider implements EmbeddingProvider {

    private static final int DIM = 64;

    private static final Map<String, String> KEYWORD_TO_TAG = Map.ofEntries(
            Map.entry("diwali", "festival"), Map.entry("festive", "festival"),
            Map.entry("delivery", "food-delivery"), Map.entry("deliveries", "food-delivery"), Map.entry("food", "food-delivery"),
            Map.entry("off", "offers"), Map.entry("discount", "offers"), Map.entry("cashback", "offers"), Map.entry("offer", "offers"),
            Map.entry("upi", "payments"), Map.entry("payment", "payments"), Map.entry("pay", "payments"),
            Map.entry("card", "credit-cards"), Map.entry("loan", "loans"),
            Map.entry("bike", "automobile"), Map.entry("car", "automobile"), Map.entry("insurance", "insurance"));

    @Override
    public double[] embed(String text) {
        double[] v = new double[DIM];
        for (String token : text.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
            if (!token.isEmpty()) v[Math.floorMod(token.hashCode(), DIM)] += 1.0;
        }
        double norm = 0;
        for (double x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < DIM; i++) v[i] /= norm;
        return v;
    }

    @Override
    public List<String> extractTags(String text) {
        Set<String> tags = new LinkedHashSet<>();
        for (String token : text.toLowerCase().split("[^\\p{L}\\p{N}]+")) {
            String tag = KEYWORD_TO_TAG.get(token);
            if (tag != null) tags.add(tag);
        }
        return List.copyOf(tags);
    }
}
