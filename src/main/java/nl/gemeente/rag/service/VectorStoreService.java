package nl.gemeente.rag.service;

import io.qdrant.client.QdrantClient;
import io.qdrant.client.grpc.Collections.Distance;
import io.qdrant.client.grpc.Collections.VectorParams;
import io.qdrant.client.grpc.Points.PointStruct;
import io.qdrant.client.grpc.Points.ScoredPoint;
import io.qdrant.client.grpc.Points.SearchPoints;
import io.qdrant.client.grpc.JsonWithInt.Value;
import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.QdrantConfig;
import nl.gemeente.rag.config.RetrievalConfig;
import nl.gemeente.rag.model.entity.Chunk;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ExecutionException;

import static io.qdrant.client.PointIdFactory.id;
import static io.qdrant.client.ValueFactory.value;
import static io.qdrant.client.VectorsFactory.vectors;

/**
 * Service for interacting with Qdrant vector database.
 * 
 * NOTE: This implementation uses the Qdrant Java client API.
 * Some methods may need adjustments based on the exact version of the client library.
 */
@Service
@Slf4j
public class VectorStoreService {

    private final QdrantClient qdrantClient;
    private final QdrantConfig qdrantConfig;
    private final RetrievalConfig retrievalConfig;

    public VectorStoreService(QdrantClient qdrantClient, 
                             QdrantConfig qdrantConfig,
                             RetrievalConfig retrievalConfig) {
        this.qdrantClient = qdrantClient;
        this.qdrantConfig = qdrantConfig;
        this.retrievalConfig = retrievalConfig;
    }

    /**
     * Ensure the collection exists, create if not.
     */
    public void ensureCollection() {
        try {
            // Try to get collection info
            try {
                qdrantClient.getCollectionInfoAsync(qdrantConfig.getCollection()).get();
                log.info("Collection '{}' already exists", qdrantConfig.getCollection());
            } catch (Exception e) {
                // Collection doesn't exist, create it
                log.info("Creating collection '{}' with vector size {}", 
                    qdrantConfig.getCollection(), qdrantConfig.getVectorSize());
                
                qdrantClient.createCollectionAsync(
                    qdrantConfig.getCollection(),
                    VectorParams.newBuilder()
                        .setSize(qdrantConfig.getVectorSize())
                        .setDistance(Distance.Cosine)
                        .build()
                ).get();
                
                log.info("Collection '{}' created successfully", qdrantConfig.getCollection());
            }
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to ensure collection exists", e);
            throw new RuntimeException("Failed to ensure collection exists", e);
        }
    }

    /**
     * Upsert chunks into Qdrant.
     * 
     * @param chunks List of chunks to upsert
     */
    public void upsertPoints(List<Chunk> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            return;
        }

        try {
            List<PointStruct> points = new ArrayList<>();
            
            for (Chunk chunk : chunks) {
                // Build payload
                Map<String, Value> payload = new HashMap<>();
                payload.put("text", value(chunk.getText()));
                
                if (chunk.getMetadata() != null) {
                    chunk.getMetadata().forEach((key, val) -> {
                        if (val != null) {
                            payload.put(key, value(val.toString()));
                        }
                    });
                }
                
                // Convert float[] to List<Float>
                List<Float> vectorList = new ArrayList<>();
                for (float v : chunk.getVector()) {
                    vectorList.add(v);
                }
                
                // Build point
                PointStruct point = PointStruct.newBuilder()
                    .setId(id(UUID.randomUUID()))
                    .setVectors(vectors(vectorList))
                    .putAllPayload(payload)
                    .build();
                
                points.add(point);
            }

            qdrantClient.upsertAsync(qdrantConfig.getCollection(), points).get();

            log.debug("Upserted {} points to Qdrant", points.size());
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to upsert points", e);
            throw new RuntimeException("Failed to upsert points", e);
        }
    }

    /**
     * Search for similar chunks.
     * 
     * @param queryVector Query embedding vector
     * @param k Number of results to return
     * @param site Optional site filter (not implemented in this version)
     * @return List of matching chunks with scores
     */
    public List<Chunk> search(float[] queryVector, int k, String site) {
        try {
            // Convert float[] to List<Float>
            List<Float> vectorList = new ArrayList<>();
            for (float v : queryVector) {
                vectorList.add(v);
            }

            // Build search request
            SearchPoints.Builder searchBuilder = SearchPoints.newBuilder()
                .setCollectionName(qdrantConfig.getCollection())
                .addAllVector(vectorList)
                .setLimit(k);

            // Add score threshold if configured
            if (retrievalConfig.getScoreThreshold() != null) {
                searchBuilder.setScoreThreshold(retrievalConfig.getScoreThreshold().floatValue());
            }

            // Execute search
            List<ScoredPoint> searchResults = qdrantClient.searchAsync(searchBuilder.build()).get();

            // Convert results to chunks
            List<Chunk> chunks = new ArrayList<>();
            for (ScoredPoint scoredPoint : searchResults) {
                Map<String, Object> metadata = new HashMap<>();
                Map<String, Value> payload = scoredPoint.getPayloadMap();
                
                String text = "";
                for (Map.Entry<String, Value> entry : payload.entrySet()) {
                    if ("text".equals(entry.getKey())) {
                        text = entry.getValue().getStringValue();
                    } else {
                        metadata.put(entry.getKey(), entry.getValue().getStringValue());
                    }
                }

                Chunk chunk = Chunk.builder()
                    .id(UUID.randomUUID().toString())
                    .text(text)
                    .metadata(metadata)
                    .score((double) scoredPoint.getScore())
                    .build();
                
                chunks.add(chunk);
            }

            log.debug("Found {} matching chunks", chunks.size());
            return chunks;

        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to search vectors", e);
            throw new RuntimeException("Failed to search vectors", e);
        }
    }

    /**
     * Delete the collection.
     */
    public void deleteCollection() {
        try {
            qdrantClient.deleteCollectionAsync(qdrantConfig.getCollection()).get();
            log.info("Deleted collection '{}'", qdrantConfig.getCollection());
        } catch (InterruptedException | ExecutionException e) {
            log.error("Failed to delete collection", e);
            throw new RuntimeException("Failed to delete collection", e);
        }
    }
}

