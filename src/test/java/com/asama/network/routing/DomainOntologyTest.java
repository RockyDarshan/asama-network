package com.asama.network.routing;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DomainOntologyTest {

    private final DomainOntology ontology = new DomainOntology();

    @Test
    void extractsTagsFromTheDiwaliPost() {
        List<String> tags = ontology.extractTags("5% off all deliveries on Diwali.");
        assertTrue(tags.containsAll(List.of("offers", "food-delivery", "festival")), "got " + tags);
    }

    @Test
    void splitsUnknownHyphenatedWords() {
        assertTrue(ontology.extractTags("home-delivery deal").contains("food-delivery"));
    }

    @Test
    void exactTagMatchIsOne() {
        assertEquals(1.0, ontology.affinity("upi", "upi"), 1e-9);
    }

    @Test
    void foodDeliveryIsStronglyComplementaryToPaymentsAndCards() {
        assertEquals(0.9, ontology.affinity("food-delivery", "payments"), 1e-9);
        assertEquals(0.9, ontology.affinity("food-delivery", "credit-cards"), 1e-9);
    }

    @Test
    void foodDeliveryIsUnrelatedToMotorcycles() {
        assertEquals(0.0, ontology.affinity("food-delivery", "motorcycles"), 1e-9);
    }

    @Test
    void sameClusterDifferentTagGetsHalfCredit() {
        assertEquals(0.5, ontology.affinity("payments", "upi"), 1e-9);
    }

    @Test
    void unknownTagsOnlyMatchThemselves() {
        assertEquals(0.0, ontology.affinity("logistics", "payments"), 1e-9);
        assertEquals(1.0, ontology.affinity("logistics", "logistics"), 1e-9);
    }

    @Test
    void canonicalisesAliasesAndCase() {
        assertEquals("e-commerce", ontology.canonical("ecommerce"));
        assertEquals("e-commerce", ontology.canonical("E-Commerce"));
        assertEquals("credit-cards", ontology.canonical(" Credit Card "));
        assertEquals("upi", ontology.canonical("UPI"));
        assertEquals("logistics", ontology.canonical("Logistics"));
        assertEquals(1, ontology.canonical(List.of("UPI", "upi")).size());
    }

    @Test
    void findsTheFestivalNamedInAPost() {
        assertEquals(Optional.of("Diwali"), ontology.festivalIn("Big DIWALI sale"));
        assertEquals(Optional.empty(), ontology.festivalIn("New bike launch"));
    }

    @Test
    void vocabularyIsSortedAndStable() {
        List<String> vocab = ontology.vocabulary();
        assertEquals(vocab.stream().sorted().toList(), vocab);
        assertTrue(vocab.contains("card-offers"));
    }
}
