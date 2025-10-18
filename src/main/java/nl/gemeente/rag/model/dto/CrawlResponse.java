package nl.gemeente.rag.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for crawl operations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrawlResponse {

    /**
     * Status of the crawl operation
     */
    private String status;

    /**
     * Number of documents crawled
     */
    private Integer documentsCrawled;

    /**
     * Additional message
     */
    private String message;
}

