package com.asama.network.routing;

import com.asama.network.llm.LlmClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * The one EmbeddingProvider in the app. Real embeddings when LLM_API_KEY is set; otherwise (or if the
 * remote call fails) the deterministic LocalEmbedder, so publishing never fails because an LLM is down.
 *
 * Tags always come from the ontology: they must be deterministic, instant and in the vocabulary that
 * tag scoring understands. The LLM adds value where meaning is fuzzy: the embedding.
 *
 * Known edge: vectors from different providers have different lengths. RelevanceScorer scores such a
 * pair as semantic 0 instead of failing, and the tag score still carries the match.
 */
@Component
public class GeminiOrFallbackEmbeddingProvider implements EmbeddingProvider {

    private static final Logger log = LoggerFactory.getLogger(GeminiOrFallbackEmbeddingProvider.class);

    private final LlmClient llmClient;
    private final LocalEmbedder localEmbedder;
    private final DomainOntology ontology;

    public GeminiOrFallbackEmbeddingProvider(LlmClient llmClient, LocalEmbedder localEmbedder, DomainOntology ontology) {
        this.llmClient = llmClient;
        this.localEmbedder = localEmbedder;
        this.ontology = ontology;
    }

    @Override
    public double[] embed(String text) {
        if (llmClient.isConfigured()) {
            try {
                return llmClient.embed(text);
            } catch (RuntimeException e) {
                log.warn("Remote embedding failed ({}); using local fallback", e.getMessage());
            }
        }
        return localEmbedder.embed(text);
    }

    @Override
    public List<String> extractTags(String text) {
        return ontology.extractTags(text);
    }
}
