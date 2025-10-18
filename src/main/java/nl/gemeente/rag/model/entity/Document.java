package nl.gemeente.rag.model.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Represents a crawled document from a municipality website.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Document {

    /**
     * Unique identifier (SHA1 hash of URL)
     */
    private String id;

    /**
     * Source URL of the document
     */
    private String url;

    /**
     * Document title
     */
    private String title;

    /**
     * Extracted text content
     */
    private String text;

    /**
     * Document type (HTML or PDF)
     */
    private DocumentType docType;

    /**
     * Publication date (if available)
     */
    private LocalDateTime publishedAt;

    /**
     * Timestamp when document was fetched
     */
    private LocalDateTime fetchedAt;

    /**
     * Source website hostname
     */
    private String site;

    /**
     * SHA256 hash of text content
     */
    private String sha256;

    /**
     * Relevance score based on keyword matching
     */
    private Double relevanceScore;

    /**
     * Path to source file (for PDFs)
     */
    private String sourcePath;

    public enum DocumentType {
        HTML,
        PDF
    }
}

