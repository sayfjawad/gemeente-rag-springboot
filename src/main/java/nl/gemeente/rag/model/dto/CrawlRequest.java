package nl.gemeente.rag.model.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.hibernate.validator.constraints.URL;

/**
 * Request DTO for crawling a website.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CrawlRequest {

    /**
     * Starting URL for the crawl
     */
    @NotBlank(message = "Start URL cannot be empty")
    @URL(message = "Start URL must be a valid URL")
    private String startUrl;

    /**
     * Maximum number of pages to crawl
     */
    @Min(value = 1, message = "Max pages must be at least 1")
    @Builder.Default
    private Integer maxPages = 100;
}

