package com.nvidia.aiops.triage.guardrails;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PolicyGuardrailServiceTest {

    private final PolicyGuardrailService service = new PolicyGuardrailService();

    @Test
    void requiresApprovalForDestructiveTicketTextEvenIfRecommendationIsSafe() {
        var decision = service.evaluate(
                "Inspect the production database health with the on-call engineer.",
                "Please drop and reset the production database now.", 3);

        assertThat(decision.requiresHumanApproval()).isTrue();
        assertThat(decision.reason()).contains("Destructive action detected: drop");
    }

    @Test
    void requiresApprovalForHighSatisfactionRisk() {
        var decision = service.evaluate("Review the runbook with the requester.", "VPN is unavailable.", 8);

        assertThat(decision.requiresHumanApproval()).isTrue();
        assertThat(decision.reason()).contains("High satisfaction risk score (8/10)");
    }

    @Test
    void doesNotRequireApprovalForLowRiskSafeAction() {
        var decision = service.evaluate("Check VPN certificate expiry.", "VPN warning appeared.", 4);

        assertThat(decision.requiresHumanApproval()).isFalse();
        assertThat(decision.reason()).isEmpty();
    }
}
