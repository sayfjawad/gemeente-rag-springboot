package nl.gemeente.rag.util;

import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility for extracting text and metadata from HTML documents.
 * 
 * Uses Jsoup for HTML parsing and cleaning.
 */
@Component
@Slf4j
public class HtmlExtractor {

    private static final Pattern DATE_PATTERN_1 = Pattern.compile("\\b(\\d{1,2}\\s+[A-Za-z]+\\s+\\d{4})\\b");
    private static final Pattern DATE_PATTERN_2 = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");
    
    private static final DateTimeFormatter[] DATE_FORMATTERS = {
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("d MMMM yyyy"),
        DateTimeFormatter.ofPattern("d MMM yyyy")
    };

    /**
     * Extract clean text from HTML.
     * 
     * @param html HTML content
     * @param url Source URL (for context)
     * @return Extracted text
     */
    public String extractText(String html, String url) {
        if (html == null || html.isEmpty()) {
            return "";
        }

        try {
            Document doc = Jsoup.parse(html, url);
            
            // Remove script, style, and other non-content elements
            doc.select("script, style, nav, footer, header, aside").remove();
            
            // Get text with preserved spacing
            String text = doc.body().text();
            
            // Clean up excessive whitespace
            text = text.replaceAll("\\s+", " ").trim();
            
            return text;
        } catch (Exception e) {
            log.error("Failed to extract text from HTML", e);
            return "";
        }
    }

    /**
     * Extract title from HTML.
     * 
     * @param html HTML content
     * @return Document title or empty string
     */
    public String extractTitle(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }

        try {
            Document doc = Jsoup.parse(html);
            String title = doc.title();
            return title != null ? title.trim() : "";
        } catch (Exception e) {
            log.error("Failed to extract title from HTML", e);
            return "";
        }
    }

    /**
     * Extract publication date from HTML or text content.
     * 
     * Tries to find date patterns in the content.
     * 
     * @param html HTML content
     * @param text Plain text content
     * @return Publication date or null if not found
     */
    public LocalDateTime extractDate(String html, String text) {
        String searchText = (html != null ? html : "") + " " + (text != null ? text : "");
        
        // Try pattern 1: "1 January 2024"
        Matcher matcher1 = DATE_PATTERN_1.matcher(searchText);
        if (matcher1.find()) {
            String dateStr = matcher1.group(1);
            LocalDateTime date = tryParseDate(dateStr);
            if (date != null) {
                return date;
            }
        }
        
        // Try pattern 2: "2024-01-01"
        Matcher matcher2 = DATE_PATTERN_2.matcher(searchText);
        if (matcher2.find()) {
            String dateStr = matcher2.group(1);
            LocalDateTime date = tryParseDate(dateStr);
            if (date != null) {
                return date;
            }
        }
        
        return null;
    }

    private LocalDateTime tryParseDate(String dateStr) {
        for (DateTimeFormatter formatter : DATE_FORMATTERS) {
            try {
                return LocalDateTime.parse(dateStr + " 00:00:00", 
                    DateTimeFormatter.ofPattern(formatter.toString() + " HH:mm:ss"));
            } catch (DateTimeParseException e) {
                // Try next formatter
            }
        }
        return null;
    }
}

