package com.nvidia.aiops.triage.rag;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import java.io.IOException;
import java.net.URI;

@Configuration
public class GeminiThoughtSignatureConfig {

    private static final String GOOGLE_HOST = "generativelanguage.googleapis.com";
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";
    private static final String DUMMY_THOUGHT_SIGNATURE = "skip_thought_signature_validator";

    @Bean
    RestClientCustomizer geminiThoughtSignatureRestClientCustomizer(ObjectMapper objectMapper) {
        return builder -> builder.requestInterceptor((request, body, execution) -> {
            if (isGoogleChatCompletion(request.getURI(), request.getMethod()) && body.length > 0) {
                body = addDummyThoughtSignature(body, objectMapper);
            }
            return execution.execute(request, body);
        });
    }

    private boolean isGoogleChatCompletion(URI uri, HttpMethod method) {
        return method == HttpMethod.POST
                && GOOGLE_HOST.equalsIgnoreCase(uri.getHost())
                && uri.getPath().endsWith(CHAT_COMPLETIONS_PATH);
    }

    private byte[] addDummyThoughtSignature(byte[] body, ObjectMapper objectMapper) throws IOException {
        JsonNode payload = objectMapper.readTree(body);
        if (!(payload instanceof ObjectNode request)) {
            return body;
        }
        JsonNode messages = request.get("messages");
        if (!(messages instanceof ArrayNode messageArray)) {
            return body;
        }

        for (JsonNode message : messageArray) {
            if (!(message instanceof ObjectNode assistantMessage)
                    || !"assistant".equals(assistantMessage.path("role").asText())) {
                continue;
            }
            JsonNode toolCalls = assistantMessage.get("tool_calls");
            if (!(toolCalls instanceof ArrayNode calls) || calls.isEmpty()
                    || !(calls.get(0) instanceof ObjectNode firstToolCall)
                    || hasThoughtSignature(firstToolCall)) {
                continue;
            }

            ObjectNode extraContent = objectField(firstToolCall, "extra_content");
            ObjectNode google = objectField(extraContent, "google");
            google.put("thought_signature", DUMMY_THOUGHT_SIGNATURE);
        }
        return objectMapper.writeValueAsBytes(request);
    }

    private boolean hasThoughtSignature(ObjectNode toolCall) {
        JsonNode extraContent = toolCall.get("extra_content");
        return hasText(toolCall.get("thought_signature"))
                || hasText(toolCall.get("thoughtSignature"))
                || extraContent != null && (hasText(extraContent.get("thought_signature"))
                        || hasText(extraContent.path("google").get("thought_signature")));
    }

    private boolean hasText(JsonNode value) {
        return value != null && value.isTextual() && !value.asText().isBlank();
    }

    private ObjectNode objectField(ObjectNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || value.isNull()) {
            return parent.putObject(field);
        }
        if (value instanceof ObjectNode object) {
            return object;
        }
        throw new IllegalStateException("Expected an object for request field: " + field);
    }
}
