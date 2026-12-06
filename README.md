# Autonomous IT & DevOps Triage Agent (ai-it-triage-agent)

[![Java](https://img.shields.io/badge/Java-21-orange.svg)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.4.13-brightgreen.svg)](https://spring.io/projects/spring-boot)
[![Spring AI](https://img.shields.io/badge/Spring%20AI-1.0.0--M6-blue.svg)](https://spring.io/projects/spring-ai)

An agentic IT/DevOps ticket triage service built with Java 21, Spring Boot, and Spring AI.

It redacts common secrets and identifiers before model calls, retrieves relevant runbooks,
queries simulated service telemetry, and applies deterministic policy guardrails that can
route risky recommendations to a human.

## Overview

`AI IT Triage Agent` turns a structured IT or DevOps ticket into a `TriageReport`. The service:

- Validates incoming ticket requests.
- Redacts emails, IPv4 addresses, NVIDIA API-key-style values, and common API tokens.
- Retrieves relevant runbooks from an in-memory vector store.
- Queries simulated service telemetry through Spring AI tools.
- Generates a structured triage analysis through an OpenAI-compatible chat endpoint.
- Adds audit information and applies approval rules for destructive or high-risk actions.
- Exposes Swagger/OpenAPI documentation and a lightweight health endpoint.

## Architecture & Performance Evolution

| Dimension | v1: Static Ticket Analyzer | v2: Autonomous AI-IT Ops Engine (This Repo) |
| :--- | :--- | :--- |
| **Core Paradigm** | Passive sentiment/satisfaction scoring | Agentic triage with RAG, telemetry correlation, and policy guardrails |
| **Concurrency & Latency** | Sequential blocking calls | **Java 21 Virtual Threads** parallel fan-out and single-pass inference (**703 ms** end-to-end) |
| **Security & Governance** | Raw text passed to classifier | Pre-LLM **PII/API-key redaction** (`nvapi-*`, IPs, emails) plus deterministic **human-in-the-loop gates** |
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

Runbooks are embedded into an in-memory `SimpleVectorStore` during application startup using
spring-ai OpenAI's local deterministic embedding model. Indexing and retrieval do not make
external embedding requests. Chat and tool-calling use the configured OpenAI-compatible endpoint.

## Key Features

### Agentic RAG and tooling

The triage agent uses Spring AI tool-calling to gather supporting operational context:

- Searches embedded IT runbooks for relevant remediation guidance.
- Queries simulated telemetry for service health and incident signals.
- Produces one structured recommendation from the ticket and retrieved context.

### Privacy-preserving request handling

The `PiiRedactionService` is applied before prompt construction. It replaces common sensitive
values in the ticket title and description, including:

- Email addresses
- IPv4 addresses
- NVIDIA-style `nvapi-*` API keys
- Common token formats, such as bearer-, API-key-, and `sk-*`-style values

Redaction is a defense-in-depth control; it does not guarantee detection of every secret or
identifier format.

### Deterministic policy guardrails

The `PolicyGuardrailService` is not delegated to the model. Destructive keywords and high-risk
intent are evaluated independently, so recommendations such as dropping a production database
require explicit human approval in the resulting report.

### OpenAI-compatible model portability

The application can use Gemini's OpenAI-compatible API by default or NVIDIA NIM through the
`nim` Spring profile. The provider and model are controlled with environment variables and
YAML configuration rather than provider-specific application code.

## Package Structure

```text
browser-stack/
├── pom.xml
├── mvnw
├── mvnw.cmd
├── src/
│   ├── main/
│   │   ├── java/com/nvidia/aiops/triage/
│   │   │   ├── AiItTriageAgentApplication.java
│   │   │   ├── agent/TicketTriageAgentService.java
│   │   │   ├── controller/TriageController.java
│   │   │   ├── guardrails/PolicyGuardrailService.java
│   │   │   ├── model/
│   │   │   │   ├── TicketRequest.java
│   │   │   │   ├── TriageAnalysis.java
│   │   │   │   └── TriageReport.java
│   │   │   ├── rag/
│   │   │   │   ├── GeminiProxyConfig.java
│   │   │   │   ├── GeminiThoughtSignatureConfig.java
│   │   │   │   ├── LocalEmbeddingConfig.java
│   │   │   │   └── RunbookVectorStoreConfig.java
│   │   │   ├── security/PiiRedactionService.java
│   │   │   └── tools/TriageTools.java
│   │   └── resources/
│   │       ├── application.yml
│   │       └── application-nim.yml
│   └── test/
│       ├── java/com/nvidia/aiops/triage/
│       └── resources/demo-tickets.http
└── README.md
```

## Requirements

- Java 21 or later
- Maven, or the included Maven Wrapper
- An OpenAI-compatible chat endpoint with a valid API key

## Quick Start

### 1. Configure credentials

#### Gemini-compatible endpoint

```bash
export AI_API_KEY="your-api-key"
export AI_MODEL="gemini-2.0-flash"
```

The default endpoint is Gemini's OpenAI-compatible API.

#### NVIDIA NIM endpoint

```bash
export AI_API_KEY="your-nvidia-api-key"
./mvnw spring-boot:run -Dspring-boot.run.profiles=nim
```

The `nim` profile uses:

- Base URL: `https://integrate.api.nvidia.com/v1`
- Model: `meta/llama-3.3-70b-instruct`

### 2. Start the application

```bash
./mvnw spring-boot:run
```

Or, on systems with Maven installed:

```bash
mvn spring-boot:run
```

### 3. Verify health

```bash
curl http://localhost:8080/api/v1/health
```

Expected response:

```json
{
  "status": "UP"
}
```

### 4. Open API documentation

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>
- Ready-to-run requests: [`src/test/resources/demo-tickets.http`](src/test/resources/demo-tickets.http)

## API

### Health check

```http
GET /api/v1/health
```

### Triage a ticket

```http
POST /api/v1/triage
Content-Type: application/json
```

```json
{
  "ticketId": "IT-1042",
  "reporterEmail": "alex.chen@example.com",
  "serviceName": "corporate-vpn",
  "title": "VPN certificate warning and slow CI jobs",
  "description": "VPN login shows a certificate warning, and our CI build runner queue has been slow since this morning.",
  "priority": "P2"
}
```

The request fields are documented in `TicketRequest` and exposed by the Swagger/OpenAPI schema.

Example with `curl`:

```bash
curl --request POST 'http://localhost:8080/api/v1/triage' \
  --header 'Content-Type: application/json' \
  --data '{
    "ticketId": "IT-1042",
    "reporterEmail": "alex.chen@example.com",
    "serviceName": "corporate-vpn",
    "title": "VPN certificate warning and slow CI jobs",
    "description": "VPN login shows a certificate warning, and our CI build runner queue has been slow since this morning.",
    "priority": "P2"
  }'
```

The response is a `TriageReport` containing the ticket's triage analysis, operational context,
recommendation, guardrail decision, and audit trail. Destructive or high-risk recommendations
can return a report that indicates human approval is required.

## Configuration

The default profile is configured by `src/main/resources/application.yml`.

| Environment variable | Default | Purpose |
|---|---|---|
| `AI_BASE_URL` | Gemini OpenAI-compatible base URL | OpenAI-compatible chat API base URL |
| `AI_API_KEY` | Empty | API key for the configured provider |
| `AI_MODEL` | `gemini-3.5-flash-lite` | Chat model identifier |

Example override:

```bash
export AI_BASE_URL="https://your-compatible-endpoint.example/v1"
export AI_API_KEY="your-api-key"
export AI_MODEL="your-model-name"
./mvnw spring-boot:run
```

The configured chat completion path is `/chat/completions`, retry attempts are limited to one,
and the default chat temperature is `0.1` with a maximum of 600 generated tokens.

## Testing

Run the complete test suite:

```bash
./mvnw test
```

The tests cover:

- Agent and prompt/tool behavior
- Human-approval policy guardrails
- Local embedding configuration
- Gemini thought-signature compatibility configuration
- PII and secret redaction

## Demo Scenarios

[`demo-tickets.http`](src/test/resources/demo-tickets.http) includes ready-to-run examples:

1. **Low-risk VPN and CI runner issue** — normal triage and context retrieval.
2. **GPU out-of-memory incident** — includes email, IP, and token values to demonstrate redaction.
3. **Production database reset** — exercises the destructive-action human-in-the-loop guardrail.

Use the file with JetBrains HTTP Client, VS Code REST Client, or equivalent HTTP tools.

## Security Notes

- Keep API keys in environment variables; do not commit credentials.
- The service redacts known sensitive patterns before model inference, but do not treat redaction as secret scanning.
- Telemetry in this repository is simulated; no production systems are contacted.
- Human approval is enforced as an application guardrail, not as a promise that the model will always respect instructions.
- Review and expand the redaction and policy rules before production use.

## Troubleshooting

### No API key configured

Set `AI_API_KEY` before starting the application:

```bash
export AI_API_KEY="your-api-key"
```

### Application cannot reach the model endpoint

Verify `AI_BASE_URL` and network/DNS access. The default Gemini-compatible endpoint is
`https://generativelanguage.googleapis.com/v1beta/openai`.

### NIM profile does not activate

Pass the profile explicitly:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=nim
```

When packaging and running a JAR, use:

```bash
java -Dspring.profiles.active=nim -jar target/ai-it-triage-agent-0.0.1-SNAPSHOT.jar
```

### Redaction behavior

Test or add patterns through `PiiRedactionServiceTest` and `PiiRedactionService`. The existing
demo request provides sample values that are safe for local testing.

## v1 Scorer vs. v2 Agentic Triage

| Capability | v1: static sentiment scorer | v2: agentic triage |
|---|---|---|
| Analysis | Keyword/rule-based sentiment | LLM-generated structured analysis |
| Operational context | No live or historical context | Retrieves relevant runbooks and can query service telemetry |
| Sensitive data | Ticket content used as submitted | Emails, IPv4 addresses, and common API tokens are redacted before model calls |
| Safety | Score only | Destructive-action and high-risk approval guardrails |
| Explainability | Sentiment label | Audit trail, root-cause summary, recommendation, and approval reason |
| Integrations | Static logic | OpenAI-compatible endpoint, including Gemini and NVIDIA NIM |
