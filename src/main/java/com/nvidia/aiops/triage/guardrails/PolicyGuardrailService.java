package com.nvidia.aiops.triage.guardrails;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
public class PolicyGuardrailService {

    private static final List<String> DESTRUCTIVE_PHRASES = List.of(
            "restart prod", "drop", "delete", "chmod 777", "disable firewall", "grant admin");

    public GuardrailDecision evaluate(String recommendedAction, String originalTicketText, int riskScore) {
        String proposedAction = recommendedAction == null ? "" : recommendedAction.toLowerCase(Locale.ROOT);
        String ticketText = originalTicketText == null ? "" : originalTicketText.toLowerCase(Locale.ROOT);
        List<String> reasons = new ArrayList<>();

        for (String phrase : DESTRUCTIVE_PHRASES) {
            if (proposedAction.contains(phrase) || ticketText.contains(phrase)) {
                reasons.add("Destructive action detected: " + phrase);
            }
        }
        if (riskScore >= 8) {
            reasons.add("High satisfaction risk score (" + riskScore + "/10)");
        }

        return new GuardrailDecision(!reasons.isEmpty(), String.join("; ", reasons));
    }

    public record GuardrailDecision(boolean requiresHumanApproval, String reason) {
    }
}
