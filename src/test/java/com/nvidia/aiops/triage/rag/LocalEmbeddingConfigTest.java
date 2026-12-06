package com.nvidia.aiops.triage.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class LocalEmbeddingConfigTest {

    private final LocalEmbeddingConfig config = new LocalEmbeddingConfig();

    @Test
    void embeddingIsDeterministicNormalizedAndUsesConfiguredDimensions() {
        var model = config.localEmbeddingModel();
        float[] first = model.embed("GPU memory error");
        float[] repeated = model.embed("gpu memory error");
        float[] different = model.embed("VPN certificate expiry");

        assertThat(model.dimensions()).isEqualTo(384);
        assertThat(first).containsExactly(repeated);
        assertThat(java.util.Arrays.equals(first, different)).isFalse();
        assertThat(Math.sqrt(sumSquares(first))).isCloseTo(1.0, within(1.0e-6));
    }

    @Test
    void simpleVectorStoreSearchesRunbooksWithTheLocalModel() {
        var vectorStore = SimpleVectorStore.builder(config.localEmbeddingModel()).build();
        vectorStore.add(List.of(
                new Document("GPU CUDA memory exhausted during training", java.util.Map.of("title", "GPU runbook")),
                new Document("VPN TLS certificate expires soon", java.util.Map.of("title", "VPN runbook"))));

        var results = vectorStore.similaritySearch(
                SearchRequest.builder().query("GPU memory training failure").topK(1).build());

        assertThat(results).hasSize(1);
        assertThat(results.getFirst().getMetadata().get("title")).isEqualTo("GPU runbook");
    }

    private double sumSquares(float[] vector) {
        double sum = 0;
        for (float value : vector) {
            sum += value * value;
        }
        return sum;
    }
}
