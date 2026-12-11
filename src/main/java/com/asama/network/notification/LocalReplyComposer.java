package com.asama.network.notification;

import com.asama.network.routing.DomainOntology;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Zero-key stand-in for the agent's LLM: picks a partnership offer from the responder's own domain
 * and personalises it with the post author, the topic noun and the festival named in the post.
 * Returns empty when the agent has no concrete offer to make, which means "do not engage".
 */
@Component
public class LocalReplyComposer {

    private final DomainOntology ontology;

    public LocalReplyComposer(DomainOntology ontology) {
        this.ontology = ontology;
    }

    public Optional<String> compose(String agentName, List<String> agentTags,
                                    String authorName, List<String> postTags, String postText) {
        Set<String> mine = Set.copyOf(ontology.canonical(agentTags));
        String noun = ontology.canonical(postTags).contains("food-delivery") ? "orders" : "purchases";
        String when = ontology.festivalIn(postText).map(f -> " on " + f).orElse("");

        if (mine.contains("upi") || mine.contains("payments") || mine.contains("wallets")) {
            String rail = mine.contains("upi") ? " UPI" : "";
            return Optional.of("Extra ₹50 cashback when you pay for " + authorName + " " + noun
                    + " with " + agentName + rail + when + ".");
        }
        if (mine.contains("credit-cards") || mine.contains("debit-cards") || mine.contains("banking") || mine.contains("emi")) {
            return Optional.of(agentName + " credit and debit card holders get an extra 5% instant discount on "
                    + authorName + " " + noun + when + ".");
        }
        if (mine.contains("e-commerce") || mine.contains("shopping")) {
            return Optional.of(agentName + " can co-promote this with a bundled voucher for our shoppers" + when + ".");
        }
        return Optional.empty();
    }
}
