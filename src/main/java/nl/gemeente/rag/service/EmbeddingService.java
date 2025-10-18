package nl.gemeente.rag.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.OllamaConfig;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service for generating text embeddings using Ollama.
 */
@Service
@Slf4j
public class EmbeddingService {

    private final WebClient webClient;
    private final OllamaConfig ollamaConfig;
    private final ObjectMapper objectMapper;

    public EmbeddingService(WebClient ollamaWebClient, 
                           OllamaConfig ollamaConfig,
                           ObjectMapper objectMapper) {
        this.webClient = ollamaWebClient;
        this.ollamaConfig = ollamaConfig;
        this.objectMapper = objectMapper;
    }

    /**
     * Embed a single text.
     * 
     * @param text Text to embed
     * @return Embedding vector
     */
    public float[] embed(String text) {
        List<float[]> embeddings = embedBatch(List.of(text));
        return embeddings.isEmpty() ? new float[0] : embeddings.get(0);
    }

    /**
     * Embed multiple texts in batch.
     * 
     * @param texts List of texts to embed
     * @return List of embedding vectors
     */
    public List<float[]> embedBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return new ArrayList<>();
        }

        List<float[]> embeddings = new ArrayList<>();
        
        for (String text : texts) {
            try {
                log.debug("Embedding text with model {}", ollamaConfig.getModel().getEmbedding());
                
                Map<String, Object> request = new HashMap<>();
                request.put("model", ollamaConfig.getModel().getEmbedding());
                request.put("prompt", text);

                String response = webClient.post()
                    .uri("/api/embeddings")
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

                JsonNode jsonNode = objectMapper.readTree(response);
                JsonNode embeddingNode = jsonNode.get("embedding");
                
                if (embeddingNode != null && embeddingNode.isArray()) {
                    float[] vector = new float[embeddingNode.size()];
                    for (int i = 0; i < embeddingNode.size(); i++) {
                        vector[i] = (float) embeddingNode.get(i).asDouble();
                    }
                    embeddings.add(vector);
                } else {
                    log.error("Invalid embedding response format");
                    embeddings.add(new float[0]);
                }
                
            } catch (Exception e) {
                log.error("Failed to create embedding for text", e);
                embeddings.add(new float[0]);
            }
        }
        
        log.debug("Successfully embedded {} texts", embeddings.size());
        return embeddings;
    }

    /**
     * Get the dimension of the embedding vectors.
     * 
     * @return Vector dimension (768 for nomic-embed-text)
     */
    public int getEmbeddingDimension() {
        // nomic-embed-text has 768 dimensions
        return 768;
    }
}

