package nl.gemeente.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for retrieval parameters.
 */
@Configuration
@ConfigurationProperties(prefix = "retrieval")
@Data
public class RetrievalConfig {

    private Integer defaultK = 6;
    private Double scoreThreshold = 0.2;
    private Double relevanceThreshold = 0.55;
}

