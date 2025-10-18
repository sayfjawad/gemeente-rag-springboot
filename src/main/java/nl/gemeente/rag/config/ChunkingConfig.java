package nl.gemeente.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for text chunking.
 */
@Configuration
@ConfigurationProperties(prefix = "chunking")
@Data
public class ChunkingConfig {

    private Integer sizeTokens = 600;
    private Integer overlapTokens = 60;
    private Integer minChunkSize = 100;
}

