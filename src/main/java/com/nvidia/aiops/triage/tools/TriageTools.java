package com.nvidia.aiops.triage.tools;

import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

@Component
public class TriageTools {

    private final VectorStore vectorStore;

    public TriageTools(VectorStore vectorStore) {
        this.vectorStore = vectorStore;
    }

    public String searchItRunbooks(String query) {
        return vectorStore.similaritySearch(SearchRequest.builder().query(query).topK(3).build()).stream()
                .map(document -> "[" + document.getMetadata().get("title") + "] " + document.getText())
                .reduce((first, second) -> first + "\n\n" + second)
                .orElse("No matching runbook was found.");
    }

    public String fetchServiceTelemetryLogs(String serviceName) {
        String service = serviceName == null ? "unknown" : serviceName.toLowerCase();
        if (service.contains("gpu") || service.contains("training") || service.contains("cuda")) {
            return "2025-03-08T10:14:02Z ERROR worker-7 CUDA out of memory: requested 2.4 GiB; "
                    + "GPU utilization 99%, allocated memory 39.2/40 GiB. p95 job latency 4.8s "
                    + "(baseline 1.1s).";
        }
        if (service.contains("vpn") || service.contains("network")) {
            return "2025-03-08T10:14:02Z WARN vpn-gateway-2 TLS certificate expires in 2 days; "
                    + "handshake retries elevated. p95 connection latency 2.3s (baseline 350ms).";
        }
        if (service.contains("ci") || service.contains("runner") || service.contains("build")) {
            return "2025-03-08T10:14:02Z ERROR runner-pool-3 workspace disk at 98%; "
                    + "GitHub Actions jobs timing out after 30m. Queue latency 11m (baseline 40s).";
        }
        if (service.contains("database") || service.contains("db")) {
            return "2025-03-08T10:14:02Z WARN db-pool active connections 200/200; "
                    + "checkout wait p95 8.6s, 14 suspected long-running queries.";
        }
        return "2025-03-08T10:14:02Z INFO " + serviceName
                + " error rate 2.1% (baseline 0.2%); p95 latency 1.9s (baseline 420ms).";
    }
}
