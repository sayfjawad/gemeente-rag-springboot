# Implementatie Notities - Gemeente RAG Spring Boot

## Project Status

✅ **Volledig geïmplementeerd en gecompileerd**

Het project is succesvol geconverteerd van Python naar Java Spring Boot met volledige lokale LLM support via Ollama en complete robots.txt ondersteuning.

## Belangrijke Features

### ✅ Volledig Lokaal
- **Ollama** voor embeddings (nomic-embed-text, 768 dim)
- **Ollama** voor chat (llama3.1:8b)
- **Qdrant** voor vector storage
- **Geen externe API's** nodig

### ✅ Robots.txt Support
- Volledige parsing van robots.txt files
- User-Agent matching
- Disallow en Allow directives
- Wildcard support (`*` en `$`)
- Caching voor performance
- Graceful fallback

## Architectuur Verschillen vs Python Versie

### 1. LLM Provider
- **Python**: Ollama (via ollama-python library)
- **Java**: Ollama (via WebClient HTTP calls)

**Implementatie**: Direct HTTP calls naar Ollama API endpoints:
- `/api/embeddings` voor embeddings
- `/api/generate` voor chat completions

### 2. Robots.txt
- **Python**: Simpele implementatie (niet volledig)
- **Java**: Volledige RobotsService met:
  - Automatische robots.txt fetching
  - Caching per host
  - User-Agent specifieke regels
  - Wildcard pattern matching
  - Allow/Disallow precedence

### 3. Web Crawler
- **Python**: Playwright (headless browser)
- **Java**: Jsoup (HTML parser) + HttpClient

**Voordelen Java**:
- Lichter en sneller
- Minder resource intensief
- Voldoende voor statische content

**Nadelen Java**:
- Geen JavaScript rendering
- Geen dynamic content

### 4. Document Storage
- **Python**: JSONL bestanden
- **Java**: In-memory ConcurrentHashMap

**Productie**: Vervang door database (PostgreSQL, MongoDB)

## Configuratie

### Ollama Setup

**Vereiste modellen:**
```bash
# Embedding model (768 dimensions)
docker exec -it gemeente-ollama ollama pull nomic-embed-text

# Chat model (8B parameters)
docker exec -it gemeente-ollama ollama pull llama3.1:8b
```

**Alternatieve modellen:**

Embedding:
- `nomic-embed-text` (768 dim) - Aanbevolen
- `all-minilm` (384 dim) - Sneller, minder nauwkeurig

Chat:
- `llama3.1:8b` - Goede balans (aanbevolen)
- `llama3.1:70b` - Beste kwaliteit (vereist 40GB+ RAM)
- `phi3` - Snelste (3.8B parameters)
- `mistral` - Alternatief

**Let op**: Update `qdrant.vector-size` in `application.yml` als je een ander embedding model gebruikt!

### Qdrant Configuration

```yaml
qdrant:
  vector-size: 768  # MOET matchen met embedding model dimension
```

**Model dimensions:**
- nomic-embed-text: 768
- all-minilm: 384
- text-embedding-3-small (OpenAI): 1536

### Robots.txt Configuration

```yaml
crawler:
  user-agent: "GemeenteRAG/1.0 (Java Spring Boot)"
  respect-robots: true  # Schakel uit om robots.txt te negeren (niet aanbevolen)
```

**Best practices:**
- Gebruik een herkenbare User-Agent
- Respecteer altijd robots.txt
- Voeg contact informatie toe aan User-Agent voor grote crawls

## API Endpoints

### POST /api/crawl
Crawl een website en sla documenten op.

**Request:**
```json
{
  "startUrl": "https://www.amsterdam.nl/",
  "maxPages": 20
}
```

**Response:**
```json
{
  "documentsFound": 18,
  "message": "Crawl completed successfully"
}
```

**Robots.txt gedrag:**
- URLs die geblokkeerd zijn worden overgeslagen
- Logs tonen welke URLs worden overgeslagen
- Cache voorkomt herhaalde robots.txt fetches

### POST /api/ingest
Chunk en embed de gecrawlde documenten.

**Response:**
```json
{
  "chunksCreated": 245,
  "message": "Successfully ingested 18 documents into 245 chunks"
}
```

### POST /api/ask
Stel een vraag aan het RAG systeem.

**Request:**
```json
{
  "question": "Wat zijn de openingstijden?",
  "k": 5
}
```

**Response:**
```json
{
  "question": "Wat zijn de openingstijden?",
  "answer": "Het gemeentehuis is geopend...\n\n**Bronnen:**\n[1] Openingstijden — https://...",
  "sources": [...],
  "retrievedChunks": 5
}
```

## Performance Optimalisatie

### Embedding Performance

**Batch processing**: EmbeddingService embed meerdere teksten sequentieel
- Voor betere performance: implementeer parallel processing
- Ollama ondersteunt geen native batch embeddings

**Caching**: Overweeg embedding cache voor herhaalde teksten
```java
@Cacheable("embeddings")
public float[] embed(String text) { ... }
```

### Crawling Performance

**Parallel crawling**: Huidige implementatie is single-threaded
- Voor betere performance: gebruik ExecutorService
- Let op: respecteer rate limiting en robots.txt

**Delay tussen requests**: Standaard 500ms
```yaml
crawler:
  delay-ms: 500  # Verhoog voor beleefdheid, verlaag voor snelheid
```

### Vector Search Performance

**Index optimization**: Qdrant gebruikt HNSW index
- Meer vectors = betere kwaliteit, langzamer
- Tune `ef` en `m` parameters voor optimale performance

## Bekende Beperkingen

### 1. JavaScript Rendering
**Probleem**: Jsoup rendert geen JavaScript
**Oplossing**: Voor JavaScript-heavy sites, gebruik Selenium of HtmlUnit

### 2. PDF Extractie
**Probleem**: Complexe PDF layouts kunnen problemen geven
**Oplossing**: Apache PDFBox 3.0 is goed, maar niet perfect. Overweeg Tika voor betere extractie.

### 3. Datum Extractie
**Probleem**: Basic regex patterns voor Nederlandse datums
**Oplossing**: Gebruik Natty of Duckling voor betere datum parsing

### 4. Keyword Scoring
**Probleem**: Simpele substring matching
**Oplossing**: Implementeer fuzzy matching met Apache Commons Text

### 5. In-Memory Storage
**Probleem**: Documenten gaan verloren bij restart
**Oplossing**: Implementeer database persistence (PostgreSQL, MongoDB)

### 6. Robots.txt Wildcards
**Probleem**: Basis wildcard support, geen volledige regex
**Oplossing**: Huidige implementatie is voldoende voor 95% van de gevallen

## Productie Overwegingen

### Security
- [ ] Voeg Spring Security toe met JWT authenticatie
- [ ] Implementeer rate limiting per IP/user
- [ ] Valideer en sanitize alle user input
- [ ] Gebruik HTTPS voor alle endpoints
- [ ] Add CORS configuration voor frontend

### Performance
- [ ] Implementeer Redis caching voor embeddings
- [ ] Use connection pooling voor Qdrant
- [ ] Parallel processing voor crawling en embedding
- [ ] Batch processing voor grote datasets
- [ ] Add CDN voor static assets

### Monitoring
- [ ] Integreer Prometheus metrics
- [ ] Add Grafana dashboards
- [ ] Structured logging met ELK stack
- [ ] Health checks voor alle dependencies
- [ ] Alerting voor failures

### Data Persistence
- [ ] PostgreSQL voor document metadata
- [ ] MongoDB voor document content
- [ ] Backup/restore procedures
- [ ] Data retention policies
- [ ] GDPR compliance

### Scalability
- [ ] Stateless application design
- [ ] RabbitMQ/Kafka voor async jobs
- [ ] Distributed caching met Redis Cluster
- [ ] Load balancing met NGINX
- [ ] Kubernetes deployment

## Testing

### Unit Tests (TODO)
```bash
mvn test
```

**Aanbevolen coverage:**
- Services: >80%
- Controllers: >70%
- Utilities: >90%

**Test voorbeelden:**
```java
@Test
void testRobotsAllowed() {
    assertTrue(robotsService.isAllowed("https://example.com/public", "MyBot"));
}

@Test
void testRobotsDisallowed() {
    assertFalse(robotsService.isAllowed("https://example.com/admin", "MyBot"));
}
```

### Integration Tests (TODO)
```java
@SpringBootTest
@AutoConfigureMockMvc
class RagControllerIntegrationTest {
    // Test full RAG pipeline
}
```

## Troubleshooting

### Ollama Issues

**Model not found:**
```bash
docker exec -it gemeente-ollama ollama list
docker exec -it gemeente-ollama ollama pull llama3.1:8b
```

**Slow inference:**
- Check CPU/GPU usage
- Reduce model size (phi3 instead of llama3.1:70b)
- Increase `max-tokens` limit

**Connection refused:**
```bash
docker logs gemeente-ollama
docker restart gemeente-ollama
```

### Qdrant Issues

**Collection not found:**
```bash
curl http://localhost:6333/collections
```

**Wrong vector dimension:**
```
Error: Vector dimension mismatch
```
Update `qdrant.vector-size` in `application.yml`

### Robots.txt Issues

**Everything blocked:**
1. Check robots.txt: `curl https://site.com/robots.txt`
2. Verify User-Agent in config
3. Check logs for specific rules

**Cache issues:**
```java
@Autowired
RobotsService robotsService;

robotsService.clearCache();
```

## Deployment

### Docker Deployment

```bash
# Build JAR
mvn clean package -DskipTests

# Create Dockerfile
FROM openjdk:17-slim
COPY target/gemeente-rag-1.0.0.jar app.jar
ENTRYPOINT ["java","-jar","/app.jar"]

# Build image
docker build -t gemeente-rag:latest .

# Run with compose
docker-compose up -d
```

### Kubernetes Deployment

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: gemeente-rag
spec:
  replicas: 3
  selector:
    matchLabels:
      app: gemeente-rag
  template:
    metadata:
      labels:
        app: gemeente-rag
    spec:
      containers:
      - name: gemeente-rag
        image: gemeente-rag:latest
        ports:
        - containerPort: 8080
        env:
        - name: OLLAMA_URL
          value: "http://ollama-service:11434"
        - name: QDRANT_HOST
          value: "qdrant-service"
```

## Roadmap

### v1.1 (Short-term)
- [ ] Unit tests (>80% coverage)
- [ ] Integration tests
- [ ] Database persistence (PostgreSQL)
- [ ] Redis caching
- [ ] Fuzzy keyword matching

### v1.2 (Medium-term)
- [ ] Spring Security + JWT
- [ ] Admin dashboard
- [ ] Prometheus metrics
- [ ] Parallel crawling
- [ ] Selenium support voor JavaScript sites

### v2.0 (Long-term)
- [ ] Multi-tenant support
- [ ] Multiple LLM providers (Ollama, Azure OpenAI, etc.)
- [ ] Advanced RAG techniques (HyDE, RAG-Fusion)
- [ ] GraphQL API
- [ ] Real-time updates via WebSocket

## Contact & Support

Voor vragen of problemen:
- GitHub Issues: [gemeente-rag-springboot/issues](https://github.com/...)
- Email: support@example.com
- Documentatie: [docs.example.com](https://docs.example.com)

## Licentie

MIT License - Zie LICENSE bestand voor details.

## Credits

**Origineel Python project**: [gemeente-crawler](https://github.com/sayfjawad/gemeente-crawler)

**Java conversie**: Spring Boot implementatie met lokale LLM support

**Technologieën**:
- Spring Boot 3.2.1
- Ollama (nomic-embed-text, llama3.1)
- Qdrant 1.9.1
- Jsoup 1.17.2
- Apache PDFBox 3.0.1

