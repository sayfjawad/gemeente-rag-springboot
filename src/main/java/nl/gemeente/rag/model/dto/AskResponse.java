package nl.gemeente.rag.model.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * Response DTO for RAG system answers.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AskResponse {

    /**
     * Generated answer
     */
    private String answer;

    /**
     * Source documents used for the answer
     */
    @Builder.Default
    private List<Source> sources = new ArrayList<>();

    /**
     * Number of chunks retrieved
     */
    private Integer hitsCount;
}

