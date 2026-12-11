package com.asama.network.routing;

import com.asama.network.domain.Post;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** STEP 2 PLACEHOLDER (delete in Step 3): lets the app boot and the publish flow run end to end. */
@Component
public class StubRelevanceRouter implements RelevanceRouter {

    private static final Logger log = LoggerFactory.getLogger(StubRelevanceRouter.class);

    @Override
    public void route(Post post) {
        log.info("Stub router: post {} saved, routing arrives in Step 3", post.getId());
    }
}
