package nl.gemeente.rag.util;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Utility for chunking text into overlapping segments.
 * 
 * Uses a simple word-based approach similar to the Python implementation.
 */
@Component
public class TextChunker {

    /**
     * Chunk text into overlapping segments.
     * 
     * @param text The text to chunk
     * @param sizeTokens Approximate chunk size in tokens (words)
     * @param overlapTokens Overlap between chunks in tokens (words)
     * @param minChunkSize Minimum chunk size to include
     * @return List of text chunks
     */
    public List<String> chunk(String text, int sizeTokens, int overlapTokens, int minChunkSize) {
        if (text == null || text.isEmpty()) {
            return new ArrayList<>();
        }

        String[] words = text.split("\\s+");
        List<String> chunks = new ArrayList<>();
        int step = sizeTokens - overlapTokens;

        for (int i = 0; i < words.length; i += step) {
            int end = Math.min(i + sizeTokens, words.length);
            String[] chunkWords = new String[end - i];
            System.arraycopy(words, i, chunkWords, 0, end - i);
            
            // Avoid very small tail chunks
            if (chunkWords.length < minChunkSize) {
                break;
            }
            
            chunks.add(String.join(" ", chunkWords));
        }

        return chunks;
    }

    /**
     * Estimate the number of tokens (words) in text.
     * 
     * @param text The text to estimate
     * @return Estimated token count
     */
    public int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return text.split("\\s+").length;
    }
}

