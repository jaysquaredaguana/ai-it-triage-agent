package com.nvidia.aiops.triage.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Configuration
public class LocalEmbeddingConfig {

    @Bean
    @Primary
    EmbeddingModel localEmbeddingModel() {
        return new LocalDeterministicEmbeddingModel();
    }

    private static final class LocalDeterministicEmbeddingModel implements EmbeddingModel {

        private static final int DIMENSIONS = 384;
        private static final Pattern TOKENS = Pattern.compile("[\\p{L}\\p{N}]+");

        @Override
        public EmbeddingResponse call(EmbeddingRequest request) {
            List<Embedding> embeddings = new ArrayList<>();
            for (int i = 0; i < request.getInstructions().size(); i++) {
                embeddings.add(new Embedding(embedText(request.getInstructions().get(i)), i));
            }
            return new EmbeddingResponse(embeddings);
        }

        @Override
        public float[] embed(Document document) {
            return embedText(document.getText());
        }

        @Override
        public int dimensions() {
            return DIMENSIONS;
        }

        private float[] embedText(String text) {
            float[] vector = new float[DIMENSIONS];
            var matcher = TOKENS.matcher(text.toLowerCase(Locale.ROOT));
            String previousToken = null;
            while (matcher.find()) {
                String token = matcher.group();
                addFeature(vector, token, 1.0f);
                if (previousToken != null) {
                    addFeature(vector, previousToken + " " + token, 0.5f);
                }
                previousToken = token;
            }

            double norm = 0;
            for (float value : vector) {
                norm += value * value;
            }
            if (norm > 0) {
                float scale = (float) (1.0 / Math.sqrt(norm));
                for (int i = 0; i < vector.length; i++) {
                    vector[i] *= scale;
                }
            }
            return vector;
        }

        private void addFeature(float[] vector, String feature, float weight) {
            int hash = feature.hashCode();
            int index = Math.floorMod(hash, DIMENSIONS);
            vector[index] += (hash & 0x80000000) == 0 ? weight : -weight;
        }
    }
}
