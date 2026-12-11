package com.asama.network.routing;

import java.util.List;

/**
 * Turns text into a vector and a tag list. Step 3 adds the Gemini/OpenAI-compatible provider and the
 * deterministic zero-key fallback behind this same interface, so no calling code changes.
 */
public interface EmbeddingProvider {
    double[] embed(String text);

    List<String> extractTags(String text);
}
