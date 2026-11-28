package com.example.claims;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;

@Entity
class Claim {
    enum Status { SUBMITTED, IN_REVIEW, NEEDS_INFO, APPROVED, REJECTED }
    enum Type { MOTOR, PROPERTY }

    @Id @GeneratedValue(strategy = GenerationType.UUID)
    UUID id;

    @Version
    long version;

    @Column(nullable = false)
    String claimant;

    String officer;

    @Enumerated(EnumType.STRING) @Column(nullable = false)
    Status status = Status.SUBMITTED;

    @Enumerated(EnumType.STRING) @Column(nullable = false)
    Type type;

    @Column(nullable = false)
    LocalDate incidentDate;

    @Column(nullable = false, length = 2000)
    String description;

    @Column(length = 2000)
    String informationRequest;

    @Column(length = 2000)
    String informationResponse;

    @Column(length = 2000)
    String decisionReason;

    protected Claim() {}
}
