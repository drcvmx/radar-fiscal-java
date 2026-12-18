package com.radar.fiscal.shared.outbox;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="outbox_events")
public class OutboxEvent {
    @Id private UUID id;
    @Column(name="aggregate_type", nullable=false) private String aggregateType;
    @Column(name="aggregate_id", nullable=false) private UUID aggregateId;
    @Column(name="event_type", nullable=false) private String eventType;
    @Column(name="partition_key", nullable=false) private String partitionKey;
    @Column(name="payload_json", nullable=false) private String payloadJson;
    @Column(nullable=false) private String status;
    @Column(nullable=false) private int attempts;
    @Column(name="published_at") private Instant publishedAt;
    @Column(name="created_at", nullable=false) private Instant createdAt;

    protected OutboxEvent() {}
    public OutboxEvent(UUID aggregateId, String eventType, String partitionKey, String payloadJson) {
        this.id=UUID.randomUUID(); this.aggregateType="EFOS_BATCH"; this.aggregateId=aggregateId;
        this.eventType=eventType; this.partitionKey=partitionKey; this.payloadJson=payloadJson;
        this.status="PENDING"; this.attempts=0; this.createdAt=Instant.now();
    }
    public UUID getId() { return id; }
    public String getEventType() { return eventType; }
    public String getPartitionKey() { return partitionKey; }
    public String getPayloadJson() { return payloadJson; }
    public String getStatus() { return status; }
    public int getAttempts() { return attempts; }
    public void setPublished(Instant instant) { this.status="PUBLISHED"; this.publishedAt=instant; }
    public void incrementAttempts() { this.attempts++; }
}
