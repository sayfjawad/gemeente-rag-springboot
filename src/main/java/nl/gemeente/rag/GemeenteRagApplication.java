package nl.gemeente.rag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Main application class for Gemeente RAG system.
 * 
 * This application provides a RAG (Retrieval-Augmented Generation) system
 * for municipality websites. It crawls website content, embeds it using OpenAI,
 * stores vectors in Qdrant, and answers questions using retrieved context.
 */
@SpringBootApplication
public class GemeenteRagApplication {

    public static void main(String[] args) {
        SpringApplication.run(GemeenteRagApplication.class, args);
    }
}

