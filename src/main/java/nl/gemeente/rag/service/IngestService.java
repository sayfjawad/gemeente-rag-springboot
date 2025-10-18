package nl.gemeente.rag.service;

import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.ChunkingConfig;
import nl.gemeente.rag.model.entity.Chunk;
import nl.gemeente.rag.model.entity.Document;
import nl.gemeente.rag.util.TextChunker;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Service for ingesting documents into the vector store.
 * 
 * Handles chunking, embedding, and upserting to Qdrant.
 */
@Service
@Slf4j
public class IngestService {

    private final ChunkingConfig chunkingConfig;
    private final TextChunker textChunker;
    private final EmbeddingService embeddingService;
    private final VectorStoreService vectorStoreService;

    public IngestService(ChunkingConfig chunkingConfig,
                        TextChunker textChunker,
                        EmbeddingService embeddingService,
                        VectorStoreService vectorStoreService) {
        this.chunkingConfig = chunkingConfig;
        this.textChunker = textChunker;
        this.embeddingService = embeddingService;
        this.vectorStoreService = vectorStoreService;
    }

    /**
     * Ingest a batch of documents.
     * 
     * @param documents Documents to ingest
     * @return Total number of chunks ingested
     */
    public int ingestDocuments(List<Document> documents) {
        log.info("Starting ingest of {} documents", documents.size());
        
        // Ensure collection exists
        vectorStoreService.ensureCollection();
        
        int totalChunks = 0;
        List<Chunk> batchChunks = new ArrayList<>();
        
        for (Document doc : documents) {
            List<Chunk> chunks = processDocument(doc);
            batchChunks.addAll(chunks);
            totalChunks += chunks.size();
            
            // Upsert in batches of 256
            if (batchChunks.size() >= 256) {
                vectorStoreService.upsertPoints(batchChunks);
                log.debug("Upserted batch of {} chunks", batchChunks.size());
                batchChunks.clear();
            }
            
            log.info("Ingested {} chunks from: {}", chunks.size(), doc.getTitle());
        }
        
        // Upsert remaining chunks
        if (!batchChunks.isEmpty()) {
            vectorStoreService.upsertPoints(batchChunks);
            log.debug("Upserted final batch of {} chunks", batchChunks.size());
        }
        
        log.info("Ingest completed. Total chunks: {}", totalChunks);
        return totalChunks;
    }

    /**
     * Process a single document: chunk, embed, and prepare for upserting.
     * 
     * @param doc Document to process
     * @return List of chunks with embeddings
     */
    public List<Chunk> processDocument(Document doc) {
        // Chunk the text
        List<String> textChunks = chunkDocument(doc);
        
        if (textChunks.isEmpty()) {
            log.warn("No chunks generated for document: {}", doc.getUrl());
            return new ArrayList<>();
        }
        
        // Embed all chunks
        List<float[]> embeddings = embeddingService.embedBatch(textChunks);
        
        // Create chunk objects
        List<Chunk> chunks = new ArrayList<>();
        for (int i = 0; i < textChunks.size(); i++) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("url", doc.getUrl());
            metadata.put("title", doc.getTitle());
            metadata.put("site", doc.getSite());
            if (doc.getPublishedAt() != null) {
                metadata.put("publishedAt", doc.getPublishedAt().toString());
            }
            
            Chunk chunk = Chunk.builder()
                .id(doc.getId() + "-" + i)
                .documentId(doc.getId())
                .text(textChunks.get(i))
                .vector(embeddings.get(i))
                .metadata(metadata)
                .build();
            
            chunks.add(chunk);
        }
        
        return chunks;
    }

    /**
     * Chunk a document into text segments.
     * 
     * @param doc Document to chunk
     * @return List of text chunks
     */
    public List<String> chunkDocument(Document doc) {
        return textChunker.chunk(
            doc.getText(),
            chunkingConfig.getSizeTokens(),
            chunkingConfig.getOverlapTokens(),
            chunkingConfig.getMinChunkSize()
        );
    }
}

