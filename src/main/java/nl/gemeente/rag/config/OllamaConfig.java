package nl.gemeente.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Configuration for Ollama local LLM.
 * 
 * Configures connection to local Ollama instance for embeddings and chat.
 */
@Configuration
@ConfigurationProperties(prefix = "ollama")
@Data
public class OllamaConfig {

    private String url = "http://localhost:11434";
    private ModelConfig model = new ModelConfig();
    private Double temperature = 0.2;
    private Integer maxTokens = 1000;

    @Data
    public static class ModelConfig {
        private String embedding = "nomic-embed-text";
        private String chat = "llama3.1:8b";
    }

    @Bean
    public WebClient ollamaWebClient() {
        return WebClient.builder()
            .baseUrl(url)
            .build();
    }
}

