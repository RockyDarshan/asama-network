package com.asama.network.notification;

import com.asama.network.routing.DomainOntology;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LocalReplyComposerTest {

    private static final String POST = "5% off all deliveries on Diwali.";

    private final DomainOntology ontology = new DomainOntology();
    private final LocalReplyComposer composer = new LocalReplyComposer(ontology);

    @Test
    void phonePeRepliesWithTheAssignmentExample() {
        Optional<String> reply = composer.compose("PhonePe",
                List.of("payments", "upi", "wallets", "cashback", "offers", "festival"),
                "Swiggy", ontology.extractTags(POST), POST);
        assertEquals("Extra \u20B950 cashback when you pay for Swiggy orders with PhonePe UPI on Diwali.", reply.orElseThrow());
    }

    @Test
    void hdfcRepliesWithACardOffer() {
        String reply = composer.compose("HDFC Bank", List.of("banking", "credit-cards", "card-offers"),
                "Swiggy", ontology.extractTags(POST), POST).orElseThrow();
        assertTrue(reply.contains("HDFC Bank") && reply.contains("card holders") && reply.contains("Diwali"), reply);
    }

    @Test
    void anAgentWithNothingRelevantToOfferStaysSilent() {
        assertTrue(composer.compose("Bajaj Auto", List.of("automotive", "motorcycles"),
                "Swiggy", ontology.extractTags(POST), POST).isEmpty());
    }
}
