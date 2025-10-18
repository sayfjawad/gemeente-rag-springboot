package nl.gemeente.rag.config;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.QdrantGrpcClient;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configuration for Qdrant vector database.
 * 
 * Configures the Qdrant client for vector storage and retrieval.
 */
@Configuration
@ConfigurationProperties(prefix = "qdrant")
@Data
public class QdrantConfig {

    private String host = "localhost";
    private Integer port = 6333;
    private String collection = "gemeente_docs";
    private Integer vectorSize = 1536;  // text-embedding-3-small dimension

    @Bean
    public QdrantClient qdrantClient() {
        return new QdrantClient(
            QdrantGrpcClient.newBuilder(host, port, false).build()
        );
    }
}

