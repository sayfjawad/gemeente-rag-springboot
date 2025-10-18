package nl.gemeente.rag.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service for parsing and checking robots.txt files.
 * 
 * Implements a simple robots.txt parser that respects the Robots Exclusion Protocol.
 */
@Service
@Slf4j
public class RobotsService {

    // Cache for parsed robots.txt files
    private final Map<String, RobotRules> robotsCache = new ConcurrentHashMap<>();

    /**
     * Check if a URL is allowed to be crawled according to robots.txt.
     * 
     * @param urlString The URL to check
     * @param userAgent The user agent string
     * @return true if crawling is allowed, false otherwise
     */
    public boolean isAllowed(String urlString, String userAgent) {
        try {
            URL url = new URL(urlString);
            String host = url.getProtocol() + "://" + url.getHost();
            if (url.getPort() != -1 && url.getPort() != 80 && url.getPort() != 443) {
                host += ":" + url.getPort();
            }
            
            RobotRules rules = getRobotRules(host, userAgent);
            String path = url.getPath();
            if (path.isEmpty()) {
                path = "/";
            }
            
            return rules.isAllowed(path);
            
        } catch (Exception e) {
            log.warn("Error checking robots.txt for {}: {}", urlString, e.getMessage());
            // If we can't parse robots.txt, allow by default (be conservative)
            return true;
        }
    }

    /**
     * Get robot rules for a host.
     * 
     * @param host The host (e.g., "https://example.com")
     * @param userAgent The user agent string
     * @return RobotRules for the host
     */
    private RobotRules getRobotRules(String host, String userAgent) {
        String cacheKey = host + "|" + userAgent;
        
        return robotsCache.computeIfAbsent(cacheKey, k -> {
            try {
                return parseRobotsTxt(host, userAgent);
            } catch (Exception e) {
                log.warn("Failed to fetch robots.txt for {}: {}", host, e.getMessage());
                // Return permissive rules if we can't fetch robots.txt
                return new RobotRules(true);
            }
        });
    }

    /**
     * Parse robots.txt file from a host.
     * 
     * @param host The host
     * @param userAgent The user agent
     * @return Parsed robot rules
     */
    private RobotRules parseRobotsTxt(String host, String userAgent) throws Exception {
        String robotsUrl = host + "/robots.txt";
        log.debug("Fetching robots.txt from: {}", robotsUrl);
        
        HttpURLConnection connection = (HttpURLConnection) new URL(robotsUrl).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestProperty("User-Agent", userAgent);
        
        int responseCode = connection.getResponseCode();
        
        // If robots.txt doesn't exist, allow everything
        if (responseCode == 404) {
            log.debug("No robots.txt found for {}, allowing all", host);
            return new RobotRules(true);
        }
        
        if (responseCode != 200) {
            log.warn("Failed to fetch robots.txt from {}: HTTP {}", robotsUrl, responseCode);
            return new RobotRules(true);
        }
        
        List<String> disallowedPaths = new ArrayList<>();
        List<String> allowedPaths = new ArrayList<>();
        boolean isRelevantUserAgent = false;
        boolean inRelevantSection = false;
        
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(connection.getInputStream()))) {
            
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                
                // Skip comments and empty lines
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                
                // Parse User-agent directive
                if (line.toLowerCase().startsWith("user-agent:")) {
                    String agent = line.substring(11).trim().toLowerCase();
                    // Check if this section applies to us
                    inRelevantSection = agent.equals("*") || 
                                      userAgent.toLowerCase().contains(agent);
                    continue;
                }
                
                if (!inRelevantSection) {
                    continue;
                }
                
                // Parse Disallow directive
                if (line.toLowerCase().startsWith("disallow:")) {
                    String path = line.substring(9).trim();
                    if (!path.isEmpty()) {
                        disallowedPaths.add(path);
                    }
                }
                
                // Parse Allow directive
                if (line.toLowerCase().startsWith("allow:")) {
                    String path = line.substring(6).trim();
                    if (!path.isEmpty()) {
                        allowedPaths.add(path);
                    }
                }
            }
        }
        
        log.debug("Parsed robots.txt for {}: {} disallowed paths, {} allowed paths", 
            host, disallowedPaths.size(), allowedPaths.size());
        
        return new RobotRules(disallowedPaths, allowedPaths);
    }

    /**
     * Clear the robots.txt cache.
     */
    public void clearCache() {
        robotsCache.clear();
        log.info("Robots.txt cache cleared");
    }

    /**
     * Internal class to represent robot rules for a host.
     */
    private static class RobotRules {
        private final List<String> disallowedPaths;
        private final List<String> allowedPaths;
        private final boolean allowAll;

        public RobotRules(boolean allowAll) {
            this.allowAll = allowAll;
            this.disallowedPaths = new ArrayList<>();
            this.allowedPaths = new ArrayList<>();
        }

        public RobotRules(List<String> disallowedPaths, List<String> allowedPaths) {
            this.allowAll = false;
            this.disallowedPaths = disallowedPaths;
            this.allowedPaths = allowedPaths;
        }

        public boolean isAllowed(String path) {
            if (allowAll) {
                return true;
            }
            
            // Check explicit Allow rules first (they take precedence)
            for (String allowedPath : allowedPaths) {
                if (pathMatches(path, allowedPath)) {
                    return true;
                }
            }
            
            // Then check Disallow rules
            for (String disallowedPath : disallowedPaths) {
                if (pathMatches(path, disallowedPath)) {
                    return false;
                }
            }
            
            // If no rules match, allow by default
            return true;
        }

        private boolean pathMatches(String path, String pattern) {
            // Simple prefix matching (robots.txt uses prefix matching)
            // A more sophisticated implementation would handle wildcards (* and $)
            if (pattern.equals("/")) {
                return true; // Disallow: / means disallow everything
            }
            
            // Handle wildcards
            if (pattern.contains("*")) {
                String regex = pattern.replace("*", ".*");
                if (pattern.endsWith("$")) {
                    regex = regex.substring(0, regex.length() - 1) + "$";
                }
                return path.matches(regex);
            }
            
            // Simple prefix match
            return path.startsWith(pattern);
        }
    }
}

