package nl.gemeente.rag.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Response DTO for ingest operations.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IngestResponse {

    /**
     * Status of the ingest operation
     */
    private String status;

    /**
     * Number of chunks ingested
     */
    private Integer chunksIngested;

    /**
     * Additional message
     */
    private String message;
}

