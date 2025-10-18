package nl.gemeente.rag.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration for web crawler.
 * 
 * Configures crawler behavior including timeouts, depth limits,
 * and keyword filtering.
 */
@Configuration
@ConfigurationProperties(prefix = "crawler")
@Data
public class CrawlerConfig {

    private String userAgent = "GemeenteRAG/1.0 (Java Spring Boot)";
    private Integer timeout = 20000;  // milliseconds
    private Integer maxDepth = 3;
    private Boolean respectRobots = true;
    private Integer minTextLength = 500;
    private List<String> keywords = new ArrayList<>();
}

