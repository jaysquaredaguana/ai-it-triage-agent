package com.nvidia.aiops.triage.rag;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GeminiThoughtSignatureConfigTest {

    private final RestClientCustomizer customizer =
            new GeminiThoughtSignatureConfig().geminiThoughtSignatureRestClientCustomizer(new ObjectMapper());

    @Test
    void addsDummySignatureToFirstGoogleAssistantToolCall() {
        RestClient.Builder builder = RestClient.builder();
        customizer.customize(builder);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String url = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";

        server.expect(requestTo(url))
                .andExpect(content().json("""
                        {
                          "messages": [
                            {
                              "role": "assistant",
                              "tool_calls": [
                                {
                                  "id": "call-1",
                                  "extra_content": {
                                    "google": {
                                      "thought_signature": "skip_thought_signature_validator"
                                    }
                                  }
                                },
                                {"id": "call-2"}
                              ]
                            }
                          ]
                        }
                        """))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        builder.build()
                .post()
                .uri(url)
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {
                          "messages": [
                            {
                              "role": "assistant",
                              "tool_calls": [{"id": "call-1"}, {"id": "call-2"}]
                            }
                          ]
                        }
                        """)
                .retrieve()
                .toBodilessEntity();

        server.verify();
    }

    @Test
    void doesNotModifyOtherHostsOrExistingSignatures() {
        RestClient.Builder builder = RestClient.builder();
        customizer.customize(builder);
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        String otherHostUrl = "https://example.com/v1/chat/completions";
        String googleUrl = "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions";
        String body = """
                {
                  "messages": [
                    {
                      "role": "assistant",
                      "tool_calls": [
                        {
                          "id": "call-1",
                          "extra_content": {
                            "google": {"thought_signature": "existing"}
                          }
                        }
                      ]
                    }
                  ]
                }
                """;

        server.expect(requestTo(otherHostUrl))
                .andExpect(content().json(body))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(googleUrl))
                .andExpect(content().json(body))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        RestClient client = builder.build();
        client.post().uri(otherHostUrl).contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().toBodilessEntity();
        client.post().uri(googleUrl).contentType(MediaType.APPLICATION_JSON).body(body)
                .retrieve().toBodilessEntity();

        server.verify();
    }
}
