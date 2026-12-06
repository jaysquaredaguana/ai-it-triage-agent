package com.nvidia.aiops.triage.security;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class PiiRedactionService {

    private static final String MASK = "[REDACTED]";
    private static final Pattern BEARER_TOKEN =
            Pattern.compile("(?i)\\bBearer\\s+[A-Za-z0-9._~+/-]+=*");
    private static final Pattern API_TOKEN =
            Pattern.compile("\\b(?:sk|nvapi)-[A-Za-z0-9_-]{8,}\\b");
    private static final Pattern EMAIL =
            Pattern.compile("(?i)\\b[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}\\b");
    private static final Pattern IPV4 =
            Pattern.compile("\\b(?:(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\.){3}"
                    + "(?:25[0-5]|2[0-4]\\d|1?\\d?\\d)\\b");

    public RedactionResult redact(String text) {
        List<String> redactedItems = new ArrayList<>();
        String sanitized = replaceMatches(text, BEARER_TOKEN, "Bearer " + MASK,
                "Bearer token", redactedItems);
        sanitized = replaceMatches(sanitized, API_TOKEN, MASK, "API token", redactedItems);
        sanitized = replaceMatches(sanitized, EMAIL, MASK, "email address", redactedItems);
        sanitized = replaceMatches(sanitized, IPV4, MASK, "IPv4 address", redactedItems);
        return new RedactionResult(sanitized, List.copyOf(redactedItems));
    }

    private String replaceMatches(
            String text, Pattern pattern, String replacement, String itemType, List<String> redactedItems) {
        Matcher matcher = pattern.matcher(text);
        StringBuffer sanitized = new StringBuffer();
        while (matcher.find()) {
            redactedItems.add(itemType);
            matcher.appendReplacement(sanitized, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sanitized);
        return sanitized.toString();
    }

    public record RedactionResult(String sanitizedText, List<String> redactedItems) {
        public int redactedCount() {
            return redactedItems.size();
        }
    }
}
