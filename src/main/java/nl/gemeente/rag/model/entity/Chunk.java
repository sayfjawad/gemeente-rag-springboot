package nl.gemeente.rag.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.HashMap;
import java.util.Map;

/**
 * Represents a text chunk with its embedding vector.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Chunk {

    /**
     * Unique identifier (documentId-chunkIndex)
     */
    private String id;

    /**
     * Parent document ID
     */
    private String documentId;

    /**
     * Chunk text content
     */
    private String text;

    /**
     * Embedding vector
     */
    private float[] vector;

    /**
     * Metadata (url, title, publishedAt, site)
     */
    @Builder.Default
    private Map<String, Object> metadata = new HashMap<>();

    /**
     * Relevance score from vector search
     */
    private Double score;
}

