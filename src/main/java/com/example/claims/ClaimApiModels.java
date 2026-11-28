package com.example.claims;

import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.util.UUID;

record SubmitClaim(@NotNull Claim.Type type, @NotNull @PastOrPresent LocalDate incidentDate,
                   @NotBlank @Size(max = 2000) String description) {}

record ClaimMessage(@NotBlank @Size(max = 2000) String message) {}

enum Decision { APPROVED, REJECTED }

record ClaimDecision(@NotNull Decision outcome, @NotBlank @Size(max = 2000) String reason) {}

record ClaimView(UUID id, Claim.Type type, LocalDate incidentDate, String description,
                 Claim.Status status, String officer, String informationRequest,
                 String informationResponse, String decisionReason) {
    static ClaimView from(Claim claim) {
        return new ClaimView(claim.id, claim.type, claim.incidentDate, claim.description,
                claim.status, claim.officer, claim.informationRequest, claim.informationResponse,
                claim.decisionReason);
    }
}
