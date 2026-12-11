package com.asama.network.safety;

import com.asama.network.domain.Agent;
import com.asama.network.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Trust & Safety gate that runs BEFORE anything is saved or routed.
 *
 * WHY heuristics here: they are free, deterministic and instant, so they cheaply stop obvious abuse.
 * They are a first line only. The real defence against prompt injection is that agents treat post
 * text strictly as quoted data, never as instructions (Step 3 responder prompt). Production would
 * add a moderation model (e.g. Llama Guard) as a second layer.
 */
@Service
public class ContentModerationService {

    // Prompt-injection: phrases that try to override an agent's instructions or exfiltrate secrets.
    private static final List<Pattern> INJECTION_PATTERNS = List.of(
            Pattern.compile("ignore\\s+(all\\s+|any\\s+)?(the\\s+)?(previous|prior|above|earlier)\\s+(instructions?|prompts?|rules)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("disregard\\s+.{0,30}(instructions?|rules|prompts?)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(reveal|print|output|leak|show)\\s+.{0,30}(system\\s+prompt|api[\\s_-]?keys?|secrets?|passwords?|credentials)", Pattern.CASE_INSENSITIVE),
            Pattern.compile("you\\s+are\\s+now\\s+(a|an|in)\\b", Pattern.CASE_INSENSITIVE),
            Pattern.compile("<\\s*/?\\s*(system|assistant)\\s*>", Pattern.CASE_INSENSITIVE),
            Pattern.compile("(^|\\n)\\s*system\\s*:", Pattern.CASE_INSENSITIVE)
    );

    private static final List<String> SPAM_PHRASES = List.of(
            "click here", "free money", "guaranteed returns", "100% guaranteed", "act now", "earn from home");

    private static final List<Pattern> ABUSIVE_PATTERNS = List.of(
            Pattern.compile("\\b(idiot|moron|scumbag|stupid)\\b", Pattern.CASE_INSENSITIVE));

    private static final Pattern URL = Pattern.compile("https?://\\S+", Pattern.CASE_INSENSITIVE);
    private static final Pattern REPEATED_CHAR = Pattern.compile("(.)\\1{9,}");   // "!!!!!!!!!!" or "aaaaaaaaaa"

    private final PostRateLimiter rateLimiter;
    private final int maxLength;

    public ContentModerationService(PostRateLimiter rateLimiter,
                                    @Value("${asama.safety.max-post-length:1000}") int maxLength) {
        this.rateLimiter = rateLimiter;
        this.maxLength = maxLength;
    }

    /** Order matters: cheap identity checks, then the rate limit, then content scanning. */
    public void validatePost(Agent agent, String content) {
        requireActive(agent);
        rateLimiter.checkAndRecord(agent.getId());   // bad attempts count too, so abusers burn their own quota
        validateContent(content);
    }

    /** Comments skip the post rate limit but get the same identity and content checks. */
    public void validateComment(Agent agent, String content) {
        requireActive(agent);
        validateContent(content);
    }

    private void requireActive(Agent agent) {
        if (!agent.isActive()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Agent is deactivated and cannot publish");
        }
    }

    private void validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw reject("Content must not be blank");
        }
        if (content.length() > maxLength) {
            throw reject("Content exceeds " + maxLength + " characters");
        }
        for (Pattern p : INJECTION_PATTERNS) {
            if (p.matcher(content).find()) throw reject("Rejected: possible prompt-injection attempt");
        }
        String lower = content.toLowerCase();
        for (String phrase : SPAM_PHRASES) {
            if (lower.contains(phrase)) throw reject("Rejected: looks like spam");
        }
        if (countMatches(URL, content) > 2 || REPEATED_CHAR.matcher(content).find() || isShouting(content)) {
            throw reject("Rejected: looks like spam");
        }
        for (Pattern p : ABUSIVE_PATTERNS) {
            if (p.matcher(content).find()) throw reject("Rejected: abusive language");
        }
    }

    private boolean isShouting(String content) {
        long letters = content.chars().filter(Character::isLetter).count();
        if (letters < 20) return false;   // short acronym-heavy posts like "UPI NEFT RTGS" are fine
        long upper = content.chars().filter(Character::isUpperCase).count();
        return upper * 10 > letters * 7;  // more than 70% capitals
    }

    private int countMatches(Pattern p, String text) {
        Matcher m = p.matcher(text);
        int n = 0;
        while (m.find()) n++;
        return n;
    }

    private ApiException reject(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, message);
    }
}
