package com.nvidia.aiops.triage.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PiiRedactionServiceTest {

    private final PiiRedactionService service = new PiiRedactionService();

    @Test
    void redactsEmailsIpv4AddressesAndBearerAndApiTokens() {
        var result = service.redact(
                "contact jane.doe@example.com from 10.20.30.40; "
                        + "Bearer eyJhbGciOi.test-token and sk-1234567890 nvapi-abcdefgh1234");

        assertThat(result.sanitizedText()).doesNotContain(
                "jane.doe@example.com", "10.20.30.40", "eyJhbGciOi.test-token",
                "sk-1234567890", "nvapi-abcdefgh1234");
        assertThat(result.redactedCount()).isEqualTo(5);
    }

    @Test
    void leavesNonIpv4AddressesAndOrdinaryTextUnchanged() {
        var result = service.redact("host 256.20.30.40 reported a timeout");

        assertThat(result.sanitizedText()).isEqualTo("host 256.20.30.40 reported a timeout");
        assertThat(result.redactedCount()).isZero();
    }
}
