package com.asama.network.routing;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * Deterministic, offline "embedding" used when no LLM key is configured.
 *
 * The vector has two blocks, then is L2-normalised:
 *   1. TOPIC block: one dimension per ontology tag = how often the text mentions that tag.
 *      Gives direct topical overlap ("both talk about offers").
 *   2. DOMAIN block: one dimension per cluster, where a mention also leans toward related clusters
 *      (food-delivery leans toward finance). Gives the complementary-domain signal.
 * DOMAIN_WEIGHT balances the two blocks.
 *
 * HONEST LIMIT: it only knows the ontology's vocabulary and shares that knowledge with the tag score,
 * so in zero-key mode the two signals are correlated. With a real embedding model the semantic signal
 * becomes independent, which is the point of the hybrid design.
 */
@Component
public class LocalEmbedder {

    private static final double DOMAIN_WEIGHT = 0.5;

    private final DomainOntology ontology;
    private final List<String> vocabulary;
    private final DomainOntology.Cluster[] clusters = DomainOntology.Cluster.values();

    public LocalEmbedder(DomainOntology ontology) {
        this.ontology = ontology;
        this.vocabulary = ontology.vocabulary();
    }

    public double[] embed(String text) {
        Map<String, Integer> mentions = ontology.countTags(text);
        double[] v = new double[vocabulary.size() + clusters.length];

        for (Map.Entry<String, Integer> m : mentions.entrySet()) {
            int idx = vocabulary.indexOf(m.getKey());
            if (idx >= 0) v[idx] += m.getValue();                       // topic block

            var cluster = ontology.clusterOf(m.getKey());
            if (cluster.isPresent()) {
                for (int k = 0; k < clusters.length; k++) {             // domain block
                    double lean = clusters[k] == cluster.get() ? 1.0 : ontology.clusterAffinity(clusters[k], cluster.get());
                    v[vocabulary.size() + k] += DOMAIN_WEIGHT * m.getValue() * lean;
                }
            }
        }
        double norm = 0;
        for (double x : v) norm += x * x;
        norm = Math.sqrt(norm);
        if (norm > 0) for (int i = 0; i < v.length; i++) v[i] /= norm;
        return v;
    }
}
