package com.nvidia.aiops.triage.rag;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class RunbookVectorStoreConfig {

    @Bean
    VectorStore runbookVectorStore(EmbeddingModel embeddingModel) {
        return SimpleVectorStore.builder(embeddingModel).build();
    }

    @Bean
    ApplicationRunner ingestRunbooks(VectorStore runbookVectorStore) {
        return args -> runbookVectorStore.add(runbooks());
    }

    private List<Document> runbooks() {
        return List.of(
                runbook("gpu-cuda-oom", "GPU CUDA Out-of-Memory on training nodes",
                        """
                                # GPU CUDA Out-of-Memory on training nodes

                                ### Symptoms
                                Training jobs fail with CUDA out-of-memory errors or GPU memory remains near capacity.

                                ### Triage
                                1. Inspect GPU memory and processes with `nvidia-smi`.
                                2. Compare allocated memory with the node's GPU capacity; identify stale processes
                                   and confirm their owners before taking action.
                                3. Reduce per-device batch size or enable gradient checkpointing, then retry on an
                                   appropriately sized node.

                                Do not terminate another team's process without owner approval.
                                """),
                runbook("vpn-certificate", "Corporate VPN SSL/TLS certificate expiration",
                        """
                                # Corporate VPN SSL/TLS certificate expiration

                                ### Symptoms
                                VPN clients report an expired or soon-to-expire TLS certificate, or handshake retries rise.

                                ### Triage
                                1. Confirm the gateway certificate expiry and presented certificate chain.
                                2. Check the client clock and the approved corporate trust-store update.
                                3. Reconnect after the certificate rollout completes.

                                Escalate if the gateway presents an unexpected issuer; do not bypass certificate
                                validation.
                                """),
                runbook("github-actions-runner", "CI/CD GitHub Actions runner timeout and disk full",
                        """
                                # CI/CD GitHub Actions runner timeout and disk full

                                ### Symptoms
                                Jobs time out, queue latency increases, or runner workspaces report low disk space.

                                ### Triage
                                1. Inspect runner disk usage and compare job duration with recent baselines.
                                2. Check runner health and identify large build caches.
                                3. Apply the documented cache cleanup policy and retry the affected job.

                                Remove only documented temporary artifacts. Do not delete shared workspaces.
                                """),
                runbook("kubernetes-secrets-mount", "Kubernetes CrashLoopBackOff from secrets mount",
                        """
                                # Kubernetes CrashLoopBackOff from secrets mount

                                ### Symptoms
                                A pod enters `CrashLoopBackOff` and events report a missing secret or failed volume mount.

                                ### Triage
                                1. Review pod events and the referenced secret name and namespace.
                                2. Confirm the secret exists in that namespace and its keys match the volume items.
                                3. Correct the mount configuration and coordinate an approved rollout.

                                Never include secret values in ticket comments or diagnostic output.
                                """),
                runbook("docker-registry-429", "Internal Docker registry rate limiting",
                        """
                                # Internal Docker registry rate limiting

                                ### Symptoms
                                Image pulls fail with HTTP 429 responses or `Retry-After` headers.

                                ### Triage
                                1. Inspect response headers and respect the server's `Retry-After` value.
                                2. Confirm the workload uses its approved robot account.
                                3. Use exponential backoff and check whether the approved image pull cache is healthy.

                                Do not bypass registry controls or share credentials.
                                """),
                runbook("database-pool-exhaustion", "Production database connection pool exhaustion",
                        """
                                # Production database connection pool exhaustion

                                ### Symptoms
                                Applications wait for connections while active connections approach the pool limit.

                                ### Triage
                                1. Compare active, idle, and waiting connections; inspect slow queries and leak diagnostics.
                                2. Confirm database capacity and identify the workload consuming connections.
                                3. Remediate leaks before considering pool-size changes.

                                Obtain approval before production-impacting changes.
                                """));
    }

    private Document runbook(String id, String title, String content) {
        return new Document(content, java.util.Map.of("id", id, "title", title, "type", "runbook"));
    }
}
