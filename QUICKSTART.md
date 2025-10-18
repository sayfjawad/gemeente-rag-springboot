# Quick Start Guide - Gemeente RAG

Een **5-minuten setup** voor een volledig lokaal draaiend RAG systeem.

## 📋 Vereisten

- Docker & Docker Compose
- Java 17+
- Maven 3.6+
- 8GB RAM minimum (16GB aanbevolen)

## 🚀 Setup in 5 Stappen

### 1️⃣ Start de Services

```bash
# Start Qdrant en Ollama
docker compose up -d

# Wacht ~30 seconden tot services ready zijn
docker ps
```

### 2️⃣ Download LLM Modellen

```bash
# Embedding model (~274 MB)
docker exec -it gemeente-ollama ollama pull nomic-embed-text

# Chat model (~4.7 GB) - dit kan 5-10 minuten duren
docker exec -it gemeente-ollama ollama pull llama3.1:8b
```

**Snellere alternatieven:**
```bash
# Kleiner chat model (~2.2 GB)
docker exec -it gemeente-ollama ollama pull phi3
```

### 3️⃣ Build de Applicatie

```bash
# Build JAR
mvn clean package -DskipTests

# Of gebruik de pre-built JAR als die er al is
ls -lh target/gemeente-rag-1.0.0.jar
```

### 4️⃣ Start de Applicatie

```bash
# Run de applicatie
java -jar target/gemeente-rag-1.0.0.jar

# Of gebruik Maven
mvn spring-boot:run
```

**Wacht tot je ziet:**
```
Started GemeenteRagApplication in X.XXX seconds
```

### 5️⃣ Test de API

```bash
# Health check
curl http://localhost:8080/api/health

# Crawl een website (start klein!)
curl -X POST http://localhost:8080/api/crawl \
  -H "Content-Type: application/json" \
  -d '{"startUrl": "https://www.amsterdam.nl/", "maxPages": 5}'

# Ingest de documenten
curl -X POST http://localhost:8080/api/ingest

# Stel een vraag
curl -X POST http://localhost:8080/api/ask \
  -H "Content-Type: application/json" \
  -d '{"question": "Wat zijn de openingstijden?"}'
```

## ✅ Verificatie

### Check Ollama

```bash
# List modellen
docker exec -it gemeente-ollama ollama list

# Test embedding
docker exec -it gemeente-ollama ollama run nomic-embed-text "test"

# Test chat
docker exec -it gemeente-ollama ollama run llama3.1:8b "Hallo!"
```

### Check Qdrant

```bash
# Open dashboard
open http://localhost:6333/dashboard

# Of via curl
curl http://localhost:6333/collections
```

### Check Applicatie

```bash
# Logs bekijken
tail -f logs/spring.log

# Of in de console als je mvn spring-boot:run gebruikt
```

## 🎯 Eerste Crawl

**Aanbevolen eerste test:**

```bash
# 1. Crawl een kleine website
curl -X POST http://localhost:8080/api/crawl \
  -H "Content-Type: application/json" \
  -d '{
    "startUrl": "https://www.amsterdam.nl/",
    "maxPages": 10
  }'

# Response:
# {
#   "documentsFound": 8,
#   "message": "Crawl completed successfully"
# }

# 2. Ingest de documenten
curl -X POST http://localhost:8080/api/ingest

# Response:
# {
#   "chunksCreated": 45,
#   "message": "Successfully ingested 8 documents into 45 chunks"
# }

# 3. Stel vragen
curl -X POST http://localhost:8080/api/ask \
  -H "Content-Type: application/json" \
  -d '{
    "question": "Wat kan ik vinden op de website van Amsterdam?",
    "k": 3
  }'
```

## 🐛 Troubleshooting

### "Connection refused" bij Ollama

```bash
# Check of Ollama draait
docker ps | grep ollama

# Restart indien nodig
docker restart gemeente-ollama

# Check logs
docker logs gemeente-ollama
```

### "Model not found"

```bash
# Pull het model opnieuw
docker exec -it gemeente-ollama ollama pull llama3.1:8b

# Verify
docker exec -it gemeente-ollama ollama list
```

### "Out of memory"

```bash
# Gebruik een kleiner model
docker exec -it gemeente-ollama ollama pull phi3

# Update application.yml:
# ollama.model.chat: phi3

# Of verhoog Java heap
java -Xmx4g -jar target/gemeente-rag-1.0.0.jar
```

### Crawl vindt geen documenten

```bash
# Check robots.txt
curl https://www.amsterdam.nl/robots.txt

# Bekijk logs voor geblokkeerde URLs
grep "disallowed by robots.txt" logs/spring.log

# Test met een andere site
curl -X POST http://localhost:8080/api/crawl \
  -H "Content-Type: application/json" \
  -d '{"startUrl": "https://www.denhaag.nl/", "maxPages": 5}'
```

## 📊 Performance Tips

### Snellere Embeddings
- Gebruik `all-minilm` (384 dim) in plaats van `nomic-embed-text` (768 dim)
- Update `qdrant.vector-size: 384` in `application.yml`

### Snellere Chat
- Gebruik `phi3` (3.8B) in plaats van `llama3.1:8b`
- Verlaag `max-tokens` in `application.yml`

### Meer Documenten
- Verhoog `maxPages` parameter
- Gebruik parallel crawling (zie IMPLEMENTATION_NOTES.md)

## 🎓 Volgende Stappen

1. **Lees de README.md** voor volledige documentatie
2. **Bekijk IMPLEMENTATION_NOTES.md** voor technische details
3. **Configureer application.yml** voor jouw use case
4. **Implementeer tests** voor productie gebruik

## 💡 Tips

- **Start klein**: Test eerst met 5-10 paginas
- **Monitor resources**: Check RAM en CPU gebruik
- **Respect robots.txt**: Gebruik een herkenbare User-Agent
- **Be polite**: Verhoog delay tussen requests voor grote crawls

## 📞 Hulp Nodig?

- Check de logs: `tail -f logs/spring.log`
- Bekijk IMPLEMENTATION_NOTES.md voor troubleshooting
- Open een issue op GitHub

## 🎉 Klaar!

Je hebt nu een volledig werkend lokaal RAG systeem! 🚀

