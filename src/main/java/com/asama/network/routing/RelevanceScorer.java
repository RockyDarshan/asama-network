package com.asama.network.routing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure math, no database: easy to unit test (Step 4) and easy to explain.
 *
 *   final = wSem * semantic + wTag * tag + wFb * feedback          (each term in [0,1], weights sum to 1)
 *
 *   semantic = max(0, cosine(post.embedding, agent.interestEmbedding))
 *   tag      = mean over post tags p of  max over agent tags a of  affinity(p, a)
 *   feedback = engaged / notified, or the cold-start prior (0.5) for a new agent
 */
@Component
public class RelevanceScorer {

    public record Breakdown(double semantic, double tag, double feedback, double finalScore, List<String> tagNotes) {}

    private final DomainOntology ontology;
    private final double wSemantic;
    private final double wTag;
    private final double wFeedback;

    public RelevanceScorer(DomainOntology ontology,
                           @Value("${asama.routing.weight-semantic:0.50}") double wSemantic,
                           @Value("${asama.routing.weight-tags:0.30}") double wTag,
                           @Value("${asama.routing.weight-feedback:0.20}") double wFeedback) {
        this.ontology = ontology;
        this.wSemantic = wSemantic;
        this.wTag = wTag;
        this.wFeedback = wFeedback;
    }

    public Breakdown score(double[] postEmbedding, List<String> postTags,
                           double[] agentEmbedding, List<String> agentTags, double feedback) {
        double semantic = cosine(postEmbedding, agentEmbedding);

        List<String> notes = new ArrayList<>();
        double tag = tagScore(ontology.canonical(postTags), ontology.canonical(agentTags), notes);

        double fb = clamp01(feedback);
        double finalScore = clamp01(wSemantic * semantic + wTag * tag + wFeedback * fb);
        return new Breakdown(semantic, tag, fb, finalScore, notes);
    }

    private double tagScore(List<String> postTags, List<String> agentTags, List<String> notes) {
        if (postTags.isEmpty() || agentTags.isEmpty()) {
            notes.add("no comparable tags");
            return 0.0;
        }
        double sum = 0;
        for (String p : postTags) {
            double best = 0;
            String bestTag = null;
            for (String a : agentTags) {
                double aff = ontology.affinity(p, a);
                if (aff > best) { best = aff; bestTag = a; }
            }
            sum += best;
            if (best >= 1.0) notes.add(p + " = " + bestTag + " (exact)");
            else if (best > 0) notes.add(p + " ~ " + bestTag + " (" + fmt(best) + ")");
            else notes.add(p + ": no match");
        }
        return sum / postTags.size();
    }

    /** One-line, human-readable explanation stored in NotificationLog.matchReason. */
    public String describe(Breakdown b) {
        return String.format(Locale.ROOT,
                "score %.2f = %.0f%% semantic %.2f + %.0f%% tags %.2f + %.0f%% feedback %.2f. Tag matches: %s",
                b.finalScore(), wSemantic * 100, b.semantic(), wTag * 100, b.tag(), wFeedback * 100, b.feedback(),
                String.join("; ", b.tagNotes()));
    }

    /**
     * Cosine similarity clamped to [0,1]. Mismatched or empty vectors (e.g. an agent embedded by a
     * different model than the post) score 0 rather than throwing, so one bad row never breaks routing.
     */
    static double cosine(double[] a, double[] b) {
        if (a == null || b == null || a.length == 0 || a.length != b.length) return 0.0;
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        if (na == 0 || nb == 0) return 0.0;
        return clamp01(dot / (Math.sqrt(na) * Math.sqrt(nb)));
    }

    private static double clamp01(double x) { return Math.max(0.0, Math.min(1.0, x)); }

    private static String fmt(double x) { return String.format(Locale.ROOT, "%.2f", x); }
}
