package com.example.claims;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
class ClaimDecisionEvents {
    private static final String TOPIC = "claim-decisions";
    private static final Logger log =
            LoggerFactory.getLogger(ClaimDecisionEvents.class);

    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    private final ObjectMapper json;

    ClaimDecisionEvents(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka,
                        ObjectMapper json) {
        this.jdbc = jdbc;
        this.kafka = kafka;
        this.json = json;
    }

    void enqueue(UUID claimId, String outcome) {
        jdbc.update("""
                INSERT INTO claim_decision_outbox (event_id, claim_id, outcome)
                VALUES (?, ?, ?)
                """, UUID.randomUUID().toString(), claimId.toString(), outcome);
    }

    @Scheduled(fixedDelay = 3000)
    void publishPending() {
        var pending = jdbc.query("""
                SELECT event_id, claim_id, outcome
                FROM claim_decision_outbox
                WHERE published_at IS NULL
                ORDER BY created_at, event_id
                LIMIT 10
                """, (row, index) -> new ClaimDecided(
                row.getString("event_id"),
                row.getString("claim_id"),
                row.getString("outcome")));

        for (var event : pending) {
            try {
                kafka.send(TOPIC, event.claimId(), json.writeValueAsString(event))
                        .get(12, TimeUnit.SECONDS);

                jdbc.update("""
                        UPDATE claim_decision_outbox
                        SET published_at = CURRENT_TIMESTAMP(6)
                        WHERE event_id = ?
                        """, event.eventId());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception exception) {
                log.warn("Event {} remains pending and will be retried",
                        event.eventId(), exception);
                return;
            }
        }
    }

    @KafkaListener(topics = TOPIC)
    void onDecision(String payload) {
        log.info("Claim decision received: {}", payload);
    }

    record ClaimDecided(String eventId, String claimId, String outcome) {}
}
