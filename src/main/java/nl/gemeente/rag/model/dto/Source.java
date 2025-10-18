package nl.gemeente.rag.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * DTO representing a source document.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Source {

    /**
     * Document title
     */
    private String title;

    /**
     * Document URL
     */
    private String url;

    /**
     * Publication date
     */
    private String publishedAt;

    /**
     * Relevance score
     */
    private Double relevanceScore;
}

