# Gemeente RAG - Spring Boot Edition

Een **Retrieval-Augmented Generation (RAG)** systeem voor gemeentelijke informatie, gebouwd met Java Spring Boot. Dit project crawlt gemeentelijke websites, embedt de content in een vector database, en beantwoordt vragen met behulp van een lokale LLM via **Ollama**.

## ✨ Features

- 🌐 **Web Crawling**: Automatisch crawlen van gemeentelijke websites met HTML en PDF support
- 🤖 **Robots.txt Support**: Volledige ondersteuning voor robots.txt om websites te respecteren
- 🔍 **Keyword Filtering**: Intelligente filtering op relevante gemeentelijke content
- 📊 **Vector Embeddings**: Lokale embeddings via Ollama (nomic-embed-text)
- 💾 **Vector Database**: Qdrant voor efficiënte similarity search
- 🧠 **RAG Pipeline**: Context-aware antwoorden via lokale LLM (Llama 3.1)
- 🚀 **REST API**: Eenvoudige API voor crawling, ingest en Q&A
- 🐳 **Docker Support**: Volledig lokaal draaibaar met Docker Compose

## 🏗️ Architectuur

```
┌─────────────┐
│   Browser   │
└──────┬──────┘
       │ HTTP
       ▼
┌─────────────────────────────────────────┐
│         Spring Boot Application         │
│  ┌────────────────────────────────────┐ │
│  │      REST Controller Layer         │ │
│  └────────────┬───────────────────────┘ │
│               │                          │
│  ┌────────────▼───────────────────────┐ │
│  │        Service Layer               │ │
│  │  • CrawlerService (+ Robots.txt)   │ │
│  │  • IngestService                   │ │
│  │  • EmbeddingService (Ollama)       │ │
│  │  • VectorStoreService (Qdrant)     │ │
│  │  • ChatService (Ollama)            │ │
│  └────────────┬───────────────────────┘ │
└───────────────┼───────────────────────── ┘
                │
       ┌────────┴────────┐
       │                 │
       ▼                 ▼
┌─────────────┐   ┌─────────────┐
│   Ollama    │   │   Qdrant    │
│  (Local LLM)│   │  (Vectors)  │
└─────────────┘   └─────────────┘
```

## 🚀 Quick Start

### Vereisten

- **Java 17** of hoger
- **Maven 3.6+**
- **Docker & Docker Compose**
- **8GB RAM** minimum (16GB aanbevolen voor grotere modellen)

### 1. Start de Services

```bash
# Start Qdrant en Ollama
docker compose up -d

# Download de benodigde Ollama modellen
docker exec -it gemeente-ollama ollama pull nomic-embed-text
docker exec -it gemeente-ollama ollama pull llama3.1:8b
```

> **Note**: Het downloaden van de modellen kan enkele minuten duren. `nomic-embed-text` is ~274MB en `llama3.1:8b` is ~4.7GB.

### 2. Configureer de Applicatie

```bash
# Kopieer environment template
cp .env.example .env

# Bewerk indien nodig (standaard waarden werken voor lokale setup)
nano .env
```

### 3. Build en Run

```bash
# Build het project
mvn clean package -DskipTests

# Run de applicatie
java -jar target/gemeente-rag-1.0.0.jar

# Of gebruik Maven direct
mvn spring-boot:run
```

De applicatie draait nu op **http://localhost:8080**

## 📖 API Gebruik

### Health Check

```bash
curl http://localhost:8080/api/health
```

### Crawl een Website

```bash
curl -X POST http://localhost:8080/api/crawl \
  -H "Content-Type: application/json" \
  -d '{
    "startUrl": "https://www.amsterdam.nl/",
    "maxPages": 20
  }'
```

**Response:**
```json
{
  "documentsFound": 18,
  "message": "Crawl completed successfully"
}
```

### Ingest Documenten

```bash
curl -X POST http://localhost:8080/api/ingest
```

**Response:**
```json
{
  "chunksCreated": 245,
  "message": "Successfully ingested 18 documents into 245 chunks"
}
```

### Stel een Vraag

```bash
curl -X POST http://localhost:8080/api/ask \
  -H "Content-Type: application/json" \
  -d '{
    "question": "Wat zijn de openingstijden van het gemeentehuis?",
    "k": 5
  }'
```

**Response:**
```json
{
  "question": "Wat zijn de openingstijden van het gemeentehuis?",
  "answer": "Het gemeentehuis is geopend van maandag tot en met vrijdag van 08:00 tot 17:00 uur...",
  "sources": [
    {
      "title": "Openingstijden en Contact",
      "url": "https://www.amsterdam.nl/contact",
      "publishedAt": "2024-01-15",
      "relevanceScore": 0.89
    }
  ],
  "retrievedChunks": 5
}
```

## 🤖 Robots.txt Support

Het systeem respecteert **volledig** de robots.txt van websites:

- ✅ Automatische detectie en parsing van robots.txt
- ✅ User-Agent matching (configurable via `crawler.user-agent`)
- ✅ Disallow en Allow directives
- ✅ Wildcard support (`*` en `$`)
- ✅ Caching voor performance
- ✅ Graceful fallback bij ontbrekende robots.txt

**Voorbeeld robots.txt:**
```
User-agent: *
Disallow: /admin/
Disallow: /private/
Allow: /public/

User-agent: GemeenteRAG
Allow: /
```

Het systeem zal automatisch:
- `/admin/` en `/private/` overslaan
- `/public/` en andere paden crawlen
- Logs genereren voor geblokkeerde URLs

## ⚙️ Configuratie

Alle configuratie gebeurt via `application.yml`:

### Ollama Settings

```yaml
ollama:
  url: http://localhost:11434
  model:
    embedding: nomic-embed-text  # 768 dimensions
    chat: llama3.1:8b            # 8B parameter model
  temperature: 0.2
  max-tokens: 1000
```

**Alternatieve modellen:**
- Embedding: `nomic-embed-text`, `all-minilm`
- Chat: `llama3.1:8b`, `llama3.1:70b`, `mistral`, `phi3`

### Qdrant Settings

```yaml
qdrant:
  host: localhost
  port: 6333
  collection: gemeente_docs
  vector-size: 768  # Must match embedding model dimension
```

### Crawler Settings

```yaml
crawler:
  user-agent: "GemeenteRAG/1.0 (Java Spring Boot)"
  timeout: 20000
  max-depth: 3
  respect-robots: true  # Enable/disable robots.txt checking
  min-text-length: 500
  keywords:
    - raadsinformatie
    - besluit
    - verordening
    # ... meer keywords
```

### Chunking Settings

```yaml
chunking:
  size-tokens: 600
  overlap-tokens: 60
  min-chunk-size: 100
```

### Retrieval Settings

```yaml
retrieval:
  default-k: 6              # Number of chunks to retrieve
  score-threshold: 0.2      # Minimum similarity score
  relevance-threshold: 0.55 # Minimum keyword relevance
```

## 🐳 Docker Setup

### Services

**Qdrant** (Vector Database)
- Port: 6333 (HTTP), 6334 (gRPC)
- Data: `./qdrant_data`

**Ollama** (Local LLM)
- Port: 11434
- Data: `./ollama_data`
- Models: nomic-embed-text, llama3.1:8b

### GPU Support (Optional)

Voor snellere inferentie met NVIDIA GPU:

```yaml
# In docker-compose.yml
ollama:
  deploy:
    resources:
      reservations:
        devices:
          - driver: nvidia
            count: 1
            capabilities: [gpu]
```

Vereist: NVIDIA Docker runtime

## 📊 Performance

### Embedding Performance

| Model | Dimension | Speed (tokens/sec) | Quality |
|-------|-----------|-------------------|---------|
| nomic-embed-text | 768 | ~5000 | Excellent |
| all-minilm | 384 | ~8000 | Good |

### Chat Performance

| Model | Parameters | Speed (tokens/sec) | RAM Usage |
|-------|-----------|-------------------|-----------|
| llama3.1:8b | 8B | ~20-30 | ~8GB |
| llama3.1:70b | 70B | ~5-10 | ~40GB |
| phi3 | 3.8B | ~40-50 | ~4GB |

*Speeds are approximate and depend on hardware (CPU/GPU)*

## 🔧 Development

### Project Structure

```
gemeente-rag-springboot/
├── src/main/java/nl/gemeente/rag/
│   ├── config/          # Configuration classes
│   │   ├── OllamaConfig.java
│   │   ├── QdrantConfig.java
│   │   └── ...
│   ├── controller/      # REST controllers
│   │   └── RagController.java
│   ├── service/         # Business logic
│   │   ├── CrawlerService.java
│   │   ├── RobotsService.java
│   │   ├── EmbeddingService.java
│   │   ├── VectorStoreService.java
│   │   ├── ChatService.java
│   │   └── IngestService.java
│   ├── model/           # DTOs and entities
│   │   ├── dto/
│   │   └── entity/
│   └── util/            # Utilities
│       ├── TextChunker.java
│       ├── HtmlExtractor.java
│       ├── PdfExtractor.java
│       └── KeywordScorer.java
├── src/main/resources/
│   └── application.yml
├── docker-compose.yml
├── pom.xml
└── README.md
```

### Build Commands

```bash
# Clean build
mvn clean install

# Run tests
mvn test

# Package without tests
mvn package -DskipTests

# Run with specific profile
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Logging

Logs zijn beschikbaar in de console en kunnen worden geconfigureerd in `application.yml`:

```yaml
logging:
  level:
    nl.gemeente.rag: DEBUG
    org.springframework.web: INFO
```

## 🧪 Testing

```bash
# Run all tests
mvn test

# Run specific test
mvn test -Dtest=CrawlerServiceTest

# With coverage
mvn test jacoco:report
```

## 🚨 Troubleshooting

### Ollama Connection Failed

```
Error: Connection refused to http://localhost:11434
```

**Oplossing:**
```bash
# Check if Ollama is running
docker ps | grep ollama

# Restart Ollama
docker restart gemeente-ollama

# Check logs
docker logs gemeente-ollama
```

### Model Not Found

```
Error: model 'llama3.1:8b' not found
```

**Oplossing:**
```bash
# Pull the model
docker exec -it gemeente-ollama ollama pull llama3.1:8b

# List available models
docker exec -it gemeente-ollama ollama list
```

### Qdrant Connection Failed

```
Error: Failed to ensure collection exists
```

**Oplossing:**
```bash
# Check if Qdrant is running
docker ps | grep qdrant

# Restart Qdrant
docker restart gemeente-qdrant

# Check Qdrant UI
open http://localhost:6333/dashboard
```

### Out of Memory

```
java.lang.OutOfMemoryError: Java heap space
```

**Oplossing:**
```bash
# Increase heap size
java -Xmx4g -jar target/gemeente-rag-1.0.0.jar
```

### Robots.txt Blocking Everything

```
DEBUG: Skipping https://example.nl/page (disallowed by robots.txt)
```

**Oplossing:**
1. Check robots.txt: `curl https://example.nl/robots.txt`
2. Adjust User-Agent in `application.yml`
3. Disable robots.txt checking (niet aanbevolen):
   ```yaml
   crawler:
     respect-robots: false
   ```

## 📝 Licentie

MIT License - zie [LICENSE](LICENSE) voor details.

## 🤝 Contributing

Contributions zijn welkom! Zie [CONTRIBUTING.md](CONTRIBUTING.md) voor guidelines.

## 📧 Contact

Voor vragen of problemen, open een issue op GitHub.

## 🙏 Credits

Gebaseerd op het originele Python project: [gemeente-crawler](https://github.com/sayfjawad/gemeente-crawler)

**Technologieën:**
- [Spring Boot](https://spring.io/projects/spring-boot)
- [Ollama](https://ollama.ai/)
- [Qdrant](https://qdrant.tech/)
- [Jsoup](https://jsoup.org/)
- [Apache PDFBox](https://pdfbox.apache.org/)

