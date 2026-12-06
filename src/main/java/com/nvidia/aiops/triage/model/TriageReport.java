package com.nvidia.aiops.triage.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.List;

public record TriageReport(
        String ticketId,
        @Min(1) @Max(10)
        int satisfactionRiskScore,
        List<String> frustrationSignals,
        String rootCauseSummary,
        String recommendedAction,
        boolean requiresHumanApproval,
        String guardrailReason,
        List<String> agentAuditTrail,
        long latencyMs) {
}
