# AI IT Triage Agent

An agentic IT/DevOps ticket triage service built with Java 21, Spring Boot, and
Spring AI. It redacts common secrets and identifiers before model calls, retrieves
relevant runbooks, can query simulated service telemetry, and routes risky
recommendations to a human.

## Architecture & Performance Evolution

| Dimension | v1: Static Ticket Analyzer | v2: Autonomous AI-IT Ops Engine (This Repo) |
| :--- | :--- | :--- |
| **Core Paradigm** | Passive sentiment/satisfaction scoring | Agentic triage with RAG, telemetry correlation & policy guardrails |
| **Concurrency & Latency** | Sequential blocking calls | **Java 21 Virtual Threads** parallel fan-out + single-pass inference (**703 ms** end-to-end) |
| **Security & Governance** | Raw text passed to classifier | Pre-LLM **PII/API-key redaction** (`nvapi-*`, IPs, emails) + deterministic **human-in-the-loop gates** |
| **Inference Portability** | Single hardcoded model | OpenAI-compatible abstraction with drop-in **NVIDIA NIM** profile (`application-nim.yml`) |

## Architecture

```text
Ticket client
    |
    v
POST /api/v1/triage
    |
    +--> Validate ticket --> Redact email/IP/token values
    |                              |
    |                              v
    |                   Spring AI ChatClient + tools
    |                    /                  \
    |          Runbook vector search     Simulated telemetry
    |                    \                  /
    |                     Triage analysis
    |                            |
    +--> Policy guardrails <-----+
                |
                v
        TriageReport + audit trail
```

Runbooks are embedded into an in-memory `SimpleVectorStore` at application
startup using a deterministic local embedding model, so indexing and retrieval
do not make external embedding requests. Chat and tool-calling use the configured
OpenAI-compatible endpoint.

## Requirements and setup

- Java 21
- Maven (or use the included Maven Wrapper)
- An OpenAI-compatible chat endpoint with a valid API key

Set credentials and model selection, then start the application:

```bash
export AI_API_KEY="your-api-key"
export AI_MODEL="gemini-2.0-flash"
./mvnw spring-boot:run
```

The default endpoint is Gemini's OpenAI-compatible API. To use NVIDIA NIM,
configure its API key and activate the included profile:

```bash
export AI_API_KEY="your-nvidia-api-key"
./mvnw spring-boot:run -Dspring-boot.run.profiles=nim
```

The default profile uses `AI_BASE_URL`, `AI_API_KEY`, and `AI_MODEL`. The `nim`
profile uses NVIDIA's endpoint and `meta/llama-3.3-70b-instruct`. Swagger UI is
available at <http://localhost:8080/swagger-ui.html>; health is at
<http://localhost:8080/api/v1/health>. Ready-to-run request examples are in
`src/test/resources/demo-tickets.http`.

## v1 scorer vs. v2 agentic triage

| Capability | v1: static sentiment scorer | v2: agentic triage |
|---|---|---|
| Analysis | Keyword/rule-based sentiment | LLM-generated structured analysis |
| Operational context | No live or historical context | Retrieves relevant runbooks and can query service telemetry |
| Sensitive data | Ticket content used as submitted | Emails, IPv4 addresses, and common API tokens are redacted before model calls |
| Safety | Score only | Destructive-action and high-risk approval guardrails |
| Explainability | Sentiment label | Audit trail, root-cause summary, recommendation, and approval reason |
| Integrations | Static logic | OpenAI-compatible endpoint, including Gemini and NVIDIA NIM |
