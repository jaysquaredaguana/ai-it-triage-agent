package com.nvidia.aiops.triage.controller;

import com.nvidia.aiops.triage.agent.TicketTriageAgentService;
import com.nvidia.aiops.triage.model.TicketRequest;
import com.nvidia.aiops.triage.model.TriageReport;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class TriageController {

    private final TicketTriageAgentService triageAgentService;

    public TriageController(TicketTriageAgentService triageAgentService) {
        this.triageAgentService = triageAgentService;
    }

    @Operation(
            summary = "Triage an IT or DevOps ticket",
            description = "Redacts common PII, analyzes the ticket with runbook and telemetry tools, "
                    + "and applies human-approval guardrails.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    required = true,
                    content = @Content(
                            schema = @Schema(implementation = TicketRequest.class),
                            examples = @ExampleObject(value = """
                                    {
                                      "ticketId": "IT-1042",
                                      "reporterEmail": "alex@example.com",
                                      "serviceName": "corporate-vpn",
                                      "title": "VPN certificate warning",
                                      "description": "VPN reports a TLS certificate near expiration.",
                                      "priority": "P2"
                                    }
                                    """))),
            responses = {
                    @ApiResponse(responseCode = "200", description = "Triage completed"),
                    @ApiResponse(responseCode = "400", description = "Invalid ticket request")
            })
    @PostMapping("/triage")
    public TriageReport triage(@Valid @RequestBody TicketRequest request) {
        return triageAgentService.triage(request);
    }

    @Operation(summary = "Check service health")
    @GetMapping("/health")
    public Map<String, String> health() {
        return Map.of("status", "UP");
    }
}
