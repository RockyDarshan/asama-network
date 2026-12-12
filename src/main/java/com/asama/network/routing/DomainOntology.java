package com.asama.network.routing;

import org.springframework.stereotype.Component;

import java.util.*;

/**
 * The platform's small, explicit "business domain map". It is the single source of truth for:
 *   1. which tags exist and which domain cluster each belongs to,
 *   2. how related two tags are (affinity), used by tag scoring AND the local embedder,
 *   3. keyword -> tag extraction for posts when no LLM is available.
 *
 * WHY an explicit ontology: plain Jaccard says "food-delivery" and "payments" share nothing (0.0), but
 * these are exactly the complementary domains the assignment wants matched. Affinity encodes that
 * business knowledge in ~30 lines, deterministically and auditably (no model needed).
 */
@Component
public class DomainOntology {

    public enum Cluster { CONSUMER, FINANCE, PROMOTIONS, AUTOMOTIVE }

    /**
     * Cluster-to-cluster affinity, rows/cols in enum order (CONSUMER, FINANCE, PROMOTIONS, AUTOMOTIVE).
     * Diagonal = 0.5: same domain but different tag (adjacent / often competitors, so only half credit).
     * CONSUMER-FINANCE = 0.9: the strongest partnership pattern (a delivery app needs payments and cards).
     */
    private static final double[][] CLUSTER_AFFINITY = {
            /* CONSUMER   */ {0.5, 0.9, 0.6, 0.0},
            /* FINANCE    */ {0.9, 0.5, 0.7, 0.2},
            /* PROMOTIONS */ {0.6, 0.7, 0.5, 0.2},
            /* AUTOMOTIVE */ {0.0, 0.2, 0.2, 0.5},
    };

    private static final Map<String, Cluster> TAG_CLUSTER = new LinkedHashMap<>();
    private static final Map<String, String> KEYWORD_TO_TAG = new HashMap<>();
    private static final Set<String> FESTIVALS =
            Set.of("diwali", "holi", "eid", "christmas", "navratri", "dussehra", "onam", "pongal");

    static {
        cluster(Cluster.CONSUMER, "food-delivery", "groceries", "e-commerce", "shopping", "restaurants",
                "travel", "retail", "electronics", "fashion");
        cluster(Cluster.FINANCE, "payments", "upi", "wallets", "banking", "credit-cards", "debit-cards",
                "emi", "loans", "insurance", "fintech");
        cluster(Cluster.PROMOTIONS, "offers", "cashback", "rewards", "discounts", "festival", "sale", "coupons", "card-offers");
        cluster(Cluster.AUTOMOTIVE, "automotive", "motorcycles", "ev", "vehicles", "dealerships");

        // every tag is also its own keyword, then add the everyday words that imply a tag
        TAG_CLUSTER.keySet().forEach(t -> KEYWORD_TO_TAG.put(t, t));
        kw("food-delivery", "food", "delivery", "deliveries", "meal", "meals", "dining", "swiggy", "zomato");
        kw("restaurants", "restaurant");
        kw("groceries", "grocery", "instamart");
        kw("e-commerce", "ecommerce", "marketplace");
        kw("shopping", "shop", "shoppers");
        kw("payments", "pay", "payment", "paying", "checkout", "transaction");
        kw("wallets", "wallet");
        kw("banking", "bank", "account");
        kw("credit-cards", "credit", "card", "credit-card");
        kw("debit-cards", "debit", "debit-card");
        kw("loans", "loan", "lending");
        kw("offers", "off", "offer", "deal", "promo", "promotion");
        kw("discounts", "discount");
        kw("coupons", "coupon", "voucher");
        kw("card-offers", "card-offer");
        kw("rewards", "reward");
        kw("festival", "festive", "diwali", "holi", "eid", "christmas", "navratri", "dussehra", "onam", "pongal");
        kw("motorcycles", "motorcycle", "bike", "scooter", "two-wheeler");
        kw("vehicles", "vehicle", "car");
        kw("ev", "electric");
        kw("automotive", "auto");
        kw("dealerships", "dealership", "dealer");
    }

    private static void cluster(Cluster c, String... tags) {
        for (String t : tags) TAG_CLUSTER.put(t, c);
    }

    private static void kw(String tag, String... words) {
        for (String w : words) KEYWORD_TO_TAG.put(w, tag);
    }

    /** Stable, sorted tag list: its order defines the dimensions of the local embedding. */
    public List<String> vocabulary() {
        return TAG_CLUSTER.keySet().stream().sorted().toList();
    }

    /** 1.0 for the same tag; otherwise the affinity of their clusters; 0.0 if either tag is unknown. */
    public double affinity(String a, String b) {
        if (a.equals(b)) return 1.0;
        Cluster ca = TAG_CLUSTER.get(a);
        Cluster cb = TAG_CLUSTER.get(b);
        if (ca == null || cb == null) return 0.0;
        return CLUSTER_AFFINITY[ca.ordinal()][cb.ordinal()];
    }

    public Optional<Cluster> clusterOf(String tag) {
        return Optional.ofNullable(TAG_CLUSTER.get(tag));
    }

    /** Raw matrix lookup between two clusters (diagonal = same-domain, different-tag credit). */
    public double clusterAffinity(Cluster a, Cluster b) {
        return CLUSTER_AFFINITY[a.ordinal()][b.ordinal()];
    }

    /** Lower-case, hyphenate and map aliases ("ecommerce" -> "e-commerce"); unknown tags pass through cleaned. */
    public String canonical(String tag) {
        String t = tag.trim().toLowerCase(Locale.ROOT).replaceAll("[\\s_]+", "-");
        String mapped = lookup(t);
        return mapped != null ? mapped : t;
    }

    public List<String> canonical(Collection<String> tags) {
        return tags.stream().map(this::canonical).distinct().toList();
    }

    /** Tags found in free text, in order of first appearance. */
    public List<String> extractTags(String text) {
        return List.copyOf(countTags(text).keySet());
    }

    /** Tag -> number of mentions. Hyphenated words that are not known as a whole are split ("home-delivery"). */
    public Map<String, Integer> countTags(String text) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String token : tokens(text)) {
            String tag = lookup(token);
            if (tag != null) {
                counts.merge(tag, 1, Integer::sum);
            } else if (token.contains("-")) {
                for (String part : token.split("-")) {
                    String t = lookup(part);
                    if (t != null) counts.merge(t, 1, Integer::sum);
                }
            }
        }
        return counts;
    }

    /** First named festival in the text, capitalised ("Diwali"), used to personalise fallback replies. */
    public Optional<String> festivalIn(String text) {
        for (String token : tokens(text)) {
            if (FESTIVALS.contains(token)) return Optional.of(Character.toUpperCase(token.charAt(0)) + token.substring(1));
        }
        return Optional.empty();
    }

    private String lookup(String token) {
        String tag = KEYWORD_TO_TAG.get(token);
        if (tag == null && token.endsWith("s")) tag = KEYWORD_TO_TAG.get(token.substring(0, token.length() - 1));
        return tag;
    }

    private List<String> tokens(String text) {
        List<String> out = new ArrayList<>();
        for (String raw : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}-]+")) {
            String t = raw.replaceAll("^-+|-+$", "");
            if (!t.isEmpty()) out.add(t);
        }
        return out;
    }
}
