package com.nvidia.aiops.triage.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import java.util.List;

public record TriageAnalysis(
        @Min(1) @Max(10) int satisfactionRiskScore,
        List<String> frustrationSignals,
        String rootCauseSummary,
        String recommendedAction) {

    public TriageAnalysis {
        if (satisfactionRiskScore < 1 || satisfactionRiskScore > 10) {
            throw new IllegalArgumentException("satisfactionRiskScore must be between 1 and 10");
        }
    }
}
