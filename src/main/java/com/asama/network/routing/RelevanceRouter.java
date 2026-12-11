package com.asama.network.routing;

import com.asama.network.domain.Post;

/** Decides who should see a post. Step 3 implements the hybrid scorer (RelevanceRoutingService). */
public interface RelevanceRouter {
    void route(Post post);
}
