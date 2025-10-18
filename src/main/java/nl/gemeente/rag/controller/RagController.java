package nl.gemeente.rag.controller;

import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.RetrievalConfig;
import nl.gemeente.rag.model.dto.*;
import nl.gemeente.rag.model.entity.Chunk;
import nl.gemeente.rag.model.entity.Document;
import nl.gemeente.rag.service.*;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * REST controller for RAG system endpoints.
 */
@RestController
@RequestMapping("/api")
@Slf4j
public class RagController {

    private final CrawlerService crawlerService;
    private final IngestService ingestService;
    private final EmbeddingService embeddingService;
    private final VectorStoreService vectorStoreService;
    private final ChatService chatService;
    private final RetrievalConfig retrievalConfig;

    // In-memory storage for crawled documents
    // In production, use a database
    private final Map<String, Document> documentStore = new ConcurrentHashMap<>();

    public RagController(CrawlerService crawlerService,
                        IngestService ingestService,
                        EmbeddingService embeddingService,
                        VectorStoreService vectorStoreService,
                        ChatService chatService,
                        RetrievalConfig retrievalConfig) {
        this.crawlerService = crawlerService;
        this.ingestService = ingestService;
        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
        this.chatService = chatService;
        this.retrievalConfig = retrievalConfig;
    }

    /**
     * Crawl a website and store documents.
     * 
     * POST /api/crawl
     * {
     *   "startUrl": "https://www.gemeente.nl/",
     *   "maxPages": 100
     * }
     */
    @PostMapping("/crawl")
    public ResponseEntity<CrawlResponse> crawl(@Valid @RequestBody CrawlRequest request) {
        log.info("Received crawl request for: {}", request.getStartUrl());
        
        try {
            List<Document> documents = crawlerService.crawl(
                request.getStartUrl(),
                request.getMaxPages()
            );
            
            // Store documents
            for (Document doc : documents) {
                documentStore.put(doc.getId(), doc);
            }
            
            return ResponseEntity.ok(CrawlResponse.builder()
                .status("success")
                .documentsCrawled(documents.size())
                .message(String.format("Successfully crawled %d documents", documents.size()))
                .build());
                
        } catch (Exception e) {
            log.error("Crawl failed", e);
            return ResponseEntity.internalServerError()
                .body(CrawlResponse.builder()
                    .status("error")
                    .documentsCrawled(0)
                    .message("Crawl failed: " + e.getMessage())
                    .build());
        }
    }

    /**
     * Ingest crawled documents into Qdrant.
     * 
     * POST /api/ingest
     */
    @PostMapping("/ingest")
    public ResponseEntity<IngestResponse> ingest() {
        log.info("Received ingest request for {} documents", documentStore.size());
        
        try {
            List<Document> documents = List.copyOf(documentStore.values());
            
            if (documents.isEmpty()) {
                return ResponseEntity.badRequest()
                    .body(IngestResponse.builder()
                        .status("error")
                        .chunksIngested(0)
                        .message("No documents to ingest. Run /api/crawl first.")
                        .build());
            }
            
            int chunksIngested = ingestService.ingestDocuments(documents);
            
            return ResponseEntity.ok(IngestResponse.builder()
                .status("success")
                .chunksIngested(chunksIngested)
                .message(String.format("Successfully ingested %d chunks from %d documents", 
                    chunksIngested, documents.size()))
                .build());
                
        } catch (Exception e) {
            log.error("Ingest failed", e);
            return ResponseEntity.internalServerError()
                .body(IngestResponse.builder()
                    .status("error")
                    .chunksIngested(0)
                    .message("Ingest failed: " + e.getMessage())
                    .build());
        }
    }

    /**
     * Ask a question to the RAG system.
     * 
     * POST /api/ask
     * {
     *   "question": "Wat zijn de parkeertarieven?",
     *   "k": 6,
     *   "site": "www.gemeente.nl"
     * }
     */
    @PostMapping("/ask")
    public ResponseEntity<AskResponse> ask(@Valid @RequestBody AskRequest request) {
        log.info("Received question: {}", request.getQuestion());
        
        try {
            // Embed the question
            float[] queryVector = embeddingService.embed(request.getQuestion());
            
            // Search for relevant chunks
            int k = request.getK() != null ? request.getK() : retrievalConfig.getDefaultK();
            List<Chunk> chunks = vectorStoreService.search(queryVector, k, request.getSite());
            
            if (chunks.isEmpty()) {
                return ResponseEntity.ok(AskResponse.builder()
                    .answer("Ik heb geen relevante informatie gevonden om deze vraag te beantwoorden.")
                    .hitsCount(0)
                    .build());
            }
            
            // Generate answer
            String answer = chatService.generateAnswer(request.getQuestion(), chunks);
            List<Source> sources = chatService.extractSources(chunks);
            
            return ResponseEntity.ok(AskResponse.builder()
                .answer(answer)
                .sources(sources)
                .hitsCount(chunks.size())
                .build());
                
        } catch (Exception e) {
            log.error("Failed to answer question", e);
            return ResponseEntity.internalServerError()
                .body(AskResponse.builder()
                    .answer("Er is een fout opgetreden bij het beantwoorden van de vraag: " + e.getMessage())
                    .hitsCount(0)
                    .build());
        }
    }

    /**
     * Health check endpoint.
     * 
     * GET /api/health
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> health = new HashMap<>();
        health.put("status", "UP");
        health.put("documentsStored", documentStore.size());
        
        try {
            vectorStoreService.ensureCollection();
            health.put("qdrantConnected", true);
        } catch (Exception e) {
            health.put("qdrantConnected", false);
            health.put("qdrantError", e.getMessage());
        }
        
        try {
            embeddingService.getEmbeddingDimension();
            health.put("openaiConnected", true);
        } catch (Exception e) {
            health.put("openaiConnected", false);
            health.put("openaiError", e.getMessage());
        }
        
        return ResponseEntity.ok(health);
    }

    /**
     * Get crawled documents count.
     * 
     * GET /api/documents/count
     */
    @GetMapping("/documents/count")
    public ResponseEntity<Map<String, Integer>> getDocumentsCount() {
        return ResponseEntity.ok(Map.of("count", documentStore.size()));
    }

    /**
     * Clear all crawled documents.
     * 
     * DELETE /api/documents
     */
    @DeleteMapping("/documents")
    public ResponseEntity<Map<String, String>> clearDocuments() {
        int count = documentStore.size();
        documentStore.clear();
        return ResponseEntity.ok(Map.of(
            "status", "success",
            "message", String.format("Cleared %d documents", count)
        ));
    }
}

