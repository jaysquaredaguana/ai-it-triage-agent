package com.nvidia.aiops.triage.model;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record TicketRequest(
        @NotBlank String ticketId,
        @NotBlank @Email String reporterEmail,
        @NotBlank String serviceName,
        @NotBlank String title,
        @NotBlank String description,
        @NotBlank String priority) {
}
