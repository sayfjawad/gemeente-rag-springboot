package nl.gemeente.rag.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.OllamaConfig;
import nl.gemeente.rag.model.dto.Source;
import nl.gemeente.rag.model.entity.Chunk;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service for generating answers using Ollama chat completions.
 */
@Service
@Slf4j
public class ChatService {

    private final WebClient webClient;
    private final OllamaConfig ollamaConfig;
    private final ObjectMapper objectMapper;

    public ChatService(WebClient ollamaWebClient, 
                      OllamaConfig ollamaConfig,
                      ObjectMapper objectMapper) {
        this.webClient = ollamaWebClient;
        this.ollamaConfig = ollamaConfig;
        this.objectMapper = objectMapper;
    }

    /**
     * Generate an answer based on the question and retrieved context.
     * 
     * @param question User's question
     * @param contexts Retrieved chunks
     * @return Generated answer with sources
     */
    public String generateAnswer(String question, List<Chunk> contexts) {
        if (contexts == null || contexts.isEmpty()) {
            return "Ik heb geen relevante informatie gevonden om deze vraag te beantwoorden.";
        }

        String prompt = buildPrompt(question, contexts);
        List<Source> sources = extractSources(contexts);

        try {
            log.debug("Generating answer with {} context chunks", contexts.size());
            
            Map<String, Object> request = new HashMap<>();
            request.put("model", ollamaConfig.getModel().getChat());
            request.put("prompt", prompt);
            request.put("stream", false);
            
            Map<String, Object> options = new HashMap<>();
            options.put("temperature", ollamaConfig.getTemperature());
            request.put("options", options);

            String response = webClient.post()
                .uri("/api/generate")
                .bodyValue(request)
                .retrieve()
                .bodyToMono(String.class)
                .block();

            JsonNode jsonNode = objectMapper.readTree(response);
            String answer = jsonNode.get("response").asText().trim();

            // Append sources
            StringBuilder result = new StringBuilder(answer);
            result.append("\n\n**Bronnen:**\n");
            for (int i = 0; i < sources.size(); i++) {
                Source source = sources.get(i);
                result.append(String.format("[%d] %s — %s", 
                    i + 1, 
                    source.getTitle() != null ? source.getTitle() : "Geen titel",
                    source.getUrl()));
                if (source.getPublishedAt() != null) {
                    result.append(String.format(" (%s)", source.getPublishedAt()));
                }
                result.append("\n");
            }

            log.debug("Successfully generated answer");
            return result.toString();

        } catch (Exception e) {
            log.error("Failed to generate answer", e);
            throw new RuntimeException("Failed to generate answer: " + e.getMessage(), e);
        }
    }

    /**
     * Build the prompt with context.
     * 
     * @param question User's question
     * @param contexts Retrieved chunks
     * @return Formatted prompt
     */
    public String buildPrompt(String question, List<Chunk> contexts) {
        String systemPrompt = getSystemPrompt();
        
        StringBuilder prompt = new StringBuilder();
        prompt.append(systemPrompt).append("\n\n");
        prompt.append("Context:\n\n");

        for (int i = 0; i < contexts.size(); i++) {
            Chunk chunk = contexts.get(i);
            String title = (String) chunk.getMetadata().getOrDefault("title", "");
            String url = (String) chunk.getMetadata().getOrDefault("url", "");
            String date = (String) chunk.getMetadata().getOrDefault("publishedAt", "");
            String text = chunk.getText();

            // Limit snippet length
            String snippet = text.length() > 1200 ? text.substring(0, 1200) + "..." : text;

            prompt.append(String.format("[%d] Titel: %s\n", i + 1, title));
            prompt.append(String.format("URL: %s\n", url));
            if (!date.isEmpty()) {
                prompt.append(String.format("Datum: %s\n", date));
            }
            prompt.append(String.format("Tekst: %s\n\n", snippet));
        }

        prompt.append(String.format("Vraag: %s\nAntwoord:", question));
        return prompt.toString();
    }

    /**
     * Extract sources from chunks.
     * 
     * @param contexts Retrieved chunks
     * @return List of sources
     */
    public List<Source> extractSources(List<Chunk> contexts) {
        List<Source> sources = new ArrayList<>();
        
        for (Chunk chunk : contexts) {
            Source source = Source.builder()
                .title((String) chunk.getMetadata().getOrDefault("title", ""))
                .url((String) chunk.getMetadata().getOrDefault("url", ""))
                .publishedAt((String) chunk.getMetadata().getOrDefault("publishedAt", ""))
                .relevanceScore(chunk.getScore())
                .build();
            sources.add(source);
        }
        
        return sources;
    }

    private String getSystemPrompt() {
        return "Je bent een behulpzame assistent voor gemeentelijke informatie. " +
               "Antwoord uitsluitend op basis van de gegeven context. " +
               "Als iets niet in de context staat, zeg dan eerlijk dat het onbekend is. " +
               "Geef een kort en feitelijk antwoord in het Nederlands.";
    }
}

