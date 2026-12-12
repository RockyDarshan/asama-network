package com.asama.network.routing;

import com.asama.network.demo.DemoAgents;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Scores the exact profiles the demo seeds, with the zero-key local embedder. */
class RelevanceScorerTest {

    private static final String POST = "5% off all deliveries on Diwali.";
    private static final double THRESHOLD = 0.65;

    private final DomainOntology ontology = new DomainOntology();
    private final LocalEmbedder embedder = new LocalEmbedder(ontology);
    private final RelevanceScorer scorer = new RelevanceScorer(ontology, 0.50, 0.30, 0.20);

    private RelevanceScorer.Breakdown score(String agentName, double feedback) {
        DemoAgents.Profile p = DemoAgents.byName(agentName);
        double[] agentEmbedding = embedder.embed(p.description() + " " + String.join(" ", p.tags()));
        return scorer.score(embedder.embed(POST), ontology.extractTags(POST), agentEmbedding, p.tags(), feedback);
    }

    @Test
    void phonePeIsNotified() {
        assertTrue(score("PhonePe", 0.5).finalScore() >= THRESHOLD);
    }

    @Test
    void hdfcBankIsNotified() {
        assertTrue(score("HDFC Bank", 0.5).finalScore() >= THRESHOLD);
    }

    @Test
    void bajajAutoIsSkippedWellBelowThreshold() {
        assertTrue(score("Bajaj Auto", 0.5).finalScore() < 0.40);
    }

    @Test
    void flipkartIsSkippedAsAnAdjacentNotComplementaryDomain() {
        assertTrue(score("Flipkart", 0.5).finalScore() < THRESHOLD);
    }

    @Test
    void finalScoreIsTheWeightedSumOfItsParts() {
        RelevanceScorer.Breakdown b = score("PhonePe", 0.5);
        assertEquals(0.5 * b.semantic() + 0.3 * b.tag() + 0.2 * b.feedback(), b.finalScore(), 1e-9);
    }

    @Test
    void coldStartPriorOfHalfContributesPointOne() {
        RelevanceScorer.Breakdown b = score("PhonePe", 0.5);
        assertEquals(0.5, b.feedback(), 1e-9);
        assertEquals(b.finalScore(), score("PhonePe", 0.5).finalScore(), 1e-9);
        assertEquals(0.1, 0.2 * b.feedback(), 1e-9);
    }

    @Test
    void feedbackMovesTheScoreByAtMostItsWeight() {
        double ignored = score("PhonePe", 0.0).finalScore();
        double engaged = score("PhonePe", 1.0).finalScore();
        assertEquals(0.2, engaged - ignored, 1e-9);
    }

    @Test
    void anAgentThatIgnoresEverythingDropsBelowTheThreshold() {
        assertTrue(score("HDFC Bank", 0.5).finalScore() >= THRESHOLD);
        assertTrue(score("HDFC Bank", 0.0).finalScore() < THRESHOLD);
    }

    @Test
    void perfectFeedbackCannotRescueAnIrrelevantAgent() {
        assertTrue(score("Bajaj Auto", 1.0).finalScore() < THRESHOLD);
    }

    @Test
    void mismatchedVectorLengthsDegradeToZeroSemantic() {
        RelevanceScorer.Breakdown b = scorer.score(new double[]{1, 0}, List.of("offers"),
                new double[]{1, 0, 0}, List.of("offers"), 0.5);
        assertEquals(0.0, b.semantic(), 1e-9);
        assertEquals(1.0, b.tag(), 1e-9);   // tags still carry the match
    }

    @Test
    void missingOrEmptyVectorsScoreZeroInsteadOfThrowing() {
        assertEquals(0.0, RelevanceScorer.cosine(null, new double[]{1}), 1e-9);
        assertEquals(0.0, RelevanceScorer.cosine(new double[]{}, new double[]{}), 1e-9);
        assertEquals(0.0, RelevanceScorer.cosine(new double[]{0, 0}, new double[]{1, 1}), 1e-9);
    }

    @Test
    void cosineOfIdenticalVectorsIsOne() {
        assertEquals(1.0, RelevanceScorer.cosine(new double[]{3, 4}, new double[]{3, 4}), 1e-9);
    }

    @Test
    void postWithoutTagsHasZeroTagScore() {
        RelevanceScorer.Breakdown b = scorer.score(new double[]{1}, List.of(), new double[]{1}, List.of("upi"), 0.5);
        assertEquals(0.0, b.tag(), 1e-9);
    }

    @Test
    void describeExplainsTheDecision() {
        String text = scorer.describe(score("PhonePe", 0.5));
        assertTrue(text.contains("semantic"));
        assertTrue(text.contains("food-delivery ~ "), "complementary match should be named: " + text);
    }
}
