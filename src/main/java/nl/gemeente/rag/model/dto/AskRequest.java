package nl.gemeente.rag.model.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO for asking questions to the RAG system.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AskRequest {

    /**
     * The question to ask
     */
    @NotBlank(message = "Question cannot be empty")
    private String question;

    /**
     * Number of chunks to retrieve (default: 6)
     */
    @Min(value = 1, message = "k must be at least 1")
    @Builder.Default
    private Integer k = 6;

    /**
     * Optional site filter (hostname)
     */
    private String site;
}

