package nl.gemeente.rag.util;

import nl.gemeente.rag.config.CrawlerConfig;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Utility for calculating keyword-based relevance scores.
 * 
 * Uses simple substring matching to determine if a document
 * is relevant based on configured keywords.
 */
@Component
public class KeywordScorer {

    private final CrawlerConfig crawlerConfig;

    public KeywordScorer(CrawlerConfig crawlerConfig) {
        this.crawlerConfig = crawlerConfig;
    }

    /**
     * Calculate relevance score for a document.
     * 
     * Checks URL, title, and text content for keyword matches.
     * 
     * @param url Document URL
     * @param title Document title
     * @param text Document text (first 1000 chars used)
     * @return Relevance score between 0.0 and 1.0
     */
    public double score(String url, String title, String text) {
        List<String> keywords = crawlerConfig.getKeywords();
        if (keywords == null || keywords.isEmpty()) {
            return 1.0; // No filtering if no keywords configured
        }

        // Combine URL, title, and beginning of text
        String haystack = buildHaystack(url, title, text);
        
        // Count keyword matches
        int matches = 0;
        for (String keyword : keywords) {
            if (haystack.contains(keyword.toLowerCase())) {
                matches++;
            }
        }

        // Return ratio of matched keywords
        return (double) matches / keywords.size();
    }

    /**
     * Check if document contains any keywords.
     * 
     * @param url Document URL
     * @param title Document title
     * @param text Document text
     * @return true if at least one keyword is found
     */
    public boolean containsKeywords(String url, String title, String text) {
        List<String> keywords = crawlerConfig.getKeywords();
        if (keywords == null || keywords.isEmpty()) {
            return true;
        }

        String haystack = buildHaystack(url, title, text);
        
        for (String keyword : keywords) {
            if (haystack.contains(keyword.toLowerCase())) {
                return true;
            }
        }
        
        return false;
    }

    private String buildHaystack(String url, String title, String text) {
        StringBuilder sb = new StringBuilder();
        
        if (url != null) {
            sb.append(url.toLowerCase()).append(" ");
        }
        if (title != null) {
            sb.append(title.toLowerCase()).append(" ");
        }
        if (text != null) {
            String textPrefix = text.length() > 1000 ? text.substring(0, 1000) : text;
            sb.append(textPrefix.toLowerCase());
        }
        
        return sb.toString();
    }
}

