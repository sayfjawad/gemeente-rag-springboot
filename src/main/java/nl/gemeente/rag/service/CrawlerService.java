package nl.gemeente.rag.service;

import lombok.extern.slf4j.Slf4j;
import nl.gemeente.rag.config.CrawlerConfig;
import nl.gemeente.rag.config.RetrievalConfig;
import nl.gemeente.rag.model.entity.Document;
import nl.gemeente.rag.util.HtmlExtractor;
import nl.gemeente.rag.util.KeywordScorer;
import nl.gemeente.rag.util.PdfExtractor;
import org.apache.commons.codec.digest.DigestUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Service for crawling municipality websites.
 * 
 * Crawls HTML and PDF documents, extracts content, and filters
 * based on keyword relevance.
 */
@Service
@Slf4j
public class CrawlerService {

    private static final Pattern PDF_PATTERN = Pattern.compile("\\.pdf($|[\\?#])", Pattern.CASE_INSENSITIVE);
    private static final Set<String> SKIP_EXTENSIONS = Set.of(
        ".jpg", ".jpeg", ".png", ".gif", ".svg", ".zip", ".exe", ".mp4", ".mp3"
    );
    private static final Set<String> SKIP_PATHS = Set.of(
        "/login", "/search", "mailto:", "tel:"
    );

    private final CrawlerConfig crawlerConfig;
    private final RetrievalConfig retrievalConfig;
    private final HtmlExtractor htmlExtractor;
    private final PdfExtractor pdfExtractor;
    private final KeywordScorer keywordScorer;
    private final RobotsService robotsService;
    private final HttpClient httpClient;

    public CrawlerService(CrawlerConfig crawlerConfig,
                         RetrievalConfig retrievalConfig,
                         HtmlExtractor htmlExtractor,
                         PdfExtractor pdfExtractor,
                         KeywordScorer keywordScorer,
                         RobotsService robotsService) {
        this.crawlerConfig = crawlerConfig;
        this.retrievalConfig = retrievalConfig;
        this.htmlExtractor = htmlExtractor;
        this.pdfExtractor = pdfExtractor;
        this.keywordScorer = keywordScorer;
        this.robotsService = robotsService;
        this.httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofMillis(crawlerConfig.getTimeout()))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    }

    /**
     * Crawl a website starting from the given URL.
     * 
     * @param startUrl Starting URL
     * @param maxPages Maximum number of pages to crawl
     * @return List of crawled documents
     */
    public List<Document> crawl(String startUrl, int maxPages) {
        log.info("Starting crawl from {} (max {} pages)", startUrl, maxPages);
        
        String allowedHost = extractHost(startUrl);
        if (allowedHost == null) {
            throw new IllegalArgumentException("Invalid start URL: " + startUrl);
        }

        Queue<String> queue = new LinkedList<>();
        Set<String> seen = ConcurrentHashMap.newKeySet();
        List<Document> documents = new ArrayList<>();

        queue.add(startUrl);
        seen.add(startUrl);

        while (!queue.isEmpty() && documents.size() < maxPages) {
            String url = queue.poll();
            
            if (!fitsScope(url, allowedHost)) {
                continue;
            }

            // Check robots.txt
            if (!robotsService.isAllowed(url, crawlerConfig.getUserAgent())) {
                log.debug("Skipping {} (disallowed by robots.txt)", url);
                continue;
            }

            try {
                if (PDF_PATTERN.matcher(url).find()) {
                    Document doc = extractPdf(url);
                    if (doc != null) {
                        documents.add(doc);
                        log.info("Crawled PDF: {} (total: {})", url, documents.size());
                    }
                } else {
                    Document doc = extractHtml(url);
                    if (doc != null) {
                        // Check relevance
                        double score = keywordScorer.score(url, doc.getTitle(), doc.getText());
                        doc.setRelevanceScore(score);

                        if (score >= retrievalConfig.getRelevanceThreshold()) {
                            documents.add(doc);
                            log.info("Crawled HTML: {} (score: {:.2f}, total: {})", 
                                url, score, documents.size());

                            // Extract links for further crawling
                            List<String> links = extractLinks(doc.getText(), url);
                            for (String link : links) {
                                if (!seen.contains(link) && fitsScope(link, allowedHost)) {
                                    seen.add(link);
                                    queue.add(link);
                                }
                            }
                        } else {
                            log.debug("Skipping {} (low relevance score: {:.2f})", url, score);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("Failed to crawl {}: {}", url, e.getMessage());
            }

            // Be polite: add small delay between requests
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }

        log.info("Crawl completed. Total documents: {}", documents.size());
        return documents;
    }

    /**
     * Extract content from HTML URL.
     * 
     * @param url URL to extract
     * @return Document or null if extraction failed
     */
    public Document extractHtml(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(url))
                .header("User-Agent", crawlerConfig.getUserAgent())
                .timeout(Duration.ofMillis(crawlerConfig.getTimeout()))
                .GET()
                .build();

            HttpResponse<String> response = httpClient.send(request, 
                HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() != 200) {
                log.debug("HTTP {} for {}", response.statusCode(), url);
                return null;
            }

            String html = response.body();
            String title = htmlExtractor.extractTitle(html);
            String text = htmlExtractor.extractText(html, url);
            LocalDateTime publishedAt = htmlExtractor.extractDate(html, text);

            if (text.length() < crawlerConfig.getMinTextLength()) {
                log.debug("Skipping {} (text too short: {} chars)", url, text.length());
                return null;
            }

            return Document.builder()
                .id(DigestUtils.sha1Hex(url))
                .url(url)
                .title(title)
                .text(text)
                .docType(Document.DocumentType.HTML)
                .publishedAt(publishedAt)
                .fetchedAt(LocalDateTime.now())
                .site(extractHost(url))
                .sha256(DigestUtils.sha256Hex(text))
                .build();

        } catch (Exception e) {
            log.error("Failed to extract HTML from {}", url, e);
            return null;
        }
    }

    /**
     * Extract content from PDF URL.
     * 
     * @param url URL to extract
     * @return Document or null if extraction failed
     */
    public Document extractPdf(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                .uri(new URI(url))
                .header("User-Agent", crawlerConfig.getUserAgent())
                .timeout(Duration.ofMillis(crawlerConfig.getTimeout()))
                .GET()
                .build();

            HttpResponse<byte[]> response = httpClient.send(request, 
                HttpResponse.BodyHandlers.ofByteArray());

            if (response.statusCode() != 200) {
                return null;
            }

            String contentType = response.headers().firstValue("content-type").orElse("");
            if (!contentType.toLowerCase().contains("pdf")) {
                return null;
            }

            byte[] pdfData = response.body();
            String text = pdfExtractor.extractText(pdfData);
            
            if (text.length() < crawlerConfig.getMinTextLength()) {
                return null;
            }

            String title = extractPdfTitle(url);
            LocalDateTime publishedAt = htmlExtractor.extractDate(null, text);

            return Document.builder()
                .id(DigestUtils.sha1Hex(url))
                .url(url)
                .title(title)
                .text(text)
                .docType(Document.DocumentType.PDF)
                .publishedAt(publishedAt)
                .fetchedAt(LocalDateTime.now())
                .site(extractHost(url))
                .sha256(DigestUtils.sha256Hex(pdfData))
                .build();

        } catch (Exception e) {
            log.error("Failed to extract PDF from {}", url, e);
            return null;
        }
    }

    private boolean fitsScope(String url, String allowedHost) {
        String host = extractHost(url);
        if (host == null || !host.equals(allowedHost)) {
            return false;
        }

        String lowerUrl = url.toLowerCase();
        
        // Check skip extensions
        for (String ext : SKIP_EXTENSIONS) {
            if (lowerUrl.contains(ext)) {
                return false;
            }
        }
        
        // Check skip paths
        for (String path : SKIP_PATHS) {
            if (lowerUrl.contains(path)) {
                return false;
            }
        }
        
        return true;
    }

    private String extractHost(String url) {
        try {
            URI uri = new URI(url);
            return uri.getHost();
        } catch (URISyntaxException e) {
            return null;
        }
    }

    private String extractPdfTitle(String url) {
        try {
            URI uri = new URI(url);
            String path = uri.getPath();
            String[] parts = path.split("/");
            return parts[parts.length - 1].replace(".pdf", "");
        } catch (URISyntaxException e) {
            return "PDF Document";
        }
    }

    private List<String> extractLinks(String html, String baseUrl) {
        List<String> links = new ArrayList<>();
        
        try {
            org.jsoup.nodes.Document doc = Jsoup.parse(html, baseUrl);
            Elements linkElements = doc.select("a[href]");
            
            for (Element link : linkElements) {
                String href = link.absUrl("href");
                if (!href.isEmpty()) {
                    links.add(href);
                }
            }
        } catch (Exception e) {
            log.debug("Failed to extract links from {}", baseUrl, e);
        }
        
        return links;
    }
}

