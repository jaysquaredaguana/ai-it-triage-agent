package com.nvidia.aiops.triage.agent;

import com.nvidia.aiops.triage.guardrails.PolicyGuardrailService;
import com.nvidia.aiops.triage.model.TicketRequest;
import com.nvidia.aiops.triage.model.TriageAnalysis;
import com.nvidia.aiops.triage.security.PiiRedactionService;
import com.nvidia.aiops.triage.tools.TriageTools;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TicketTriageAgentServiceTest {

    @Test
    void prefetchesRunbooksAndTelemetryConcurrentlyOnVirtualThreadsBeforeOnePrompt() throws Exception {
        ChatClient.Builder chatClientBuilder = mock(ChatClient.Builder.class);
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
        TriageTools triageTools = mock(TriageTools.class);
        CountDownLatch bothPrefetchesStarted = new CountDownLatch(2);
        AtomicInteger virtualThreadCalls = new AtomicInteger();
        AtomicReference<String> userPrompt = new AtomicReference<>();

        when(chatClientBuilder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(request);
        when(request.system(anyString())).thenReturn(request);
        when(request.user(anyString())).thenAnswer(invocation -> {
            userPrompt.set(invocation.getArgument(0));
            return request;
        });
        when(request.call()).thenReturn(response);
        when(response.entity(TriageAnalysis.class))
                .thenReturn(new TriageAnalysis(3, java.util.List.of(), "Likely cause", "Safe action"));
        when(triageTools.searchItRunbooks(anyString())).thenAnswer(invocation -> {
            recordVirtualThreadAndAwaitPeer(virtualThreadCalls, bothPrefetchesStarted);
            return "GPU runbook context";
        });
        when(triageTools.fetchServiceTelemetryLogs(anyString())).thenAnswer(invocation -> {
            recordVirtualThreadAndAwaitPeer(virtualThreadCalls, bothPrefetchesStarted);
            return "GPU telemetry context";
        });

        var service = new TicketTriageAgentService(
                chatClientBuilder, new PiiRedactionService(), new PolicyGuardrailService(), triageTools);
        var report = service.triage(new TicketRequest(
                "ticket-1", "reporter@example.com", "gpu", "OOM", "Training failed", "P2"));

        assertThat(virtualThreadCalls).hasValue(2);
        assertThat(userPrompt.get())
                .contains("GPU runbook context", "GPU telemetry context")
                .doesNotContain("reporter@example.com");
        assertThat(report.agentAuditTrail())
                .anySatisfy(entry -> assertThat(entry)
                        .startsWith("Parallel VirtualThread pre-fetch completed in "));
        assertThat(report.latencyMs()).isGreaterThanOrEqualTo(0);
        verify(chatClient).prompt();
        verify(response).entity(TriageAnalysis.class);
    }

    private void recordVirtualThreadAndAwaitPeer(
            AtomicInteger virtualThreadCalls, CountDownLatch bothPrefetchesStarted) throws InterruptedException {
        if (Thread.currentThread().isVirtual()) {
            virtualThreadCalls.incrementAndGet();
        }
        bothPrefetchesStarted.countDown();
        if (!bothPrefetchesStarted.await(2, TimeUnit.SECONDS)) {
            throw new AssertionError("Runbook and telemetry prefetch did not run concurrently");
        }
    }
}
