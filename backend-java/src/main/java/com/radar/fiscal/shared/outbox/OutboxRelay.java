package com.radar.fiscal.shared.outbox;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Component
public class OutboxRelay {
    private final OutboxEventRepository repository;
    private final KafkaTemplate<String,String> kafkaTemplate;

    public OutboxRelay(OutboxEventRepository repository, KafkaTemplate<String,String> kafkaTemplate) {
        this.repository=repository; this.kafkaTemplate=kafkaTemplate;
    }

    @Scheduled(fixedDelayString="${radar.outbox.poll-ms:2000}")
    @Transactional
    public void relay() {
        for (OutboxEvent event : repository.findTop100ByStatusOrderByCreatedAtAsc("PENDING")) {
            try {
                event.incrementAttempts();
                kafkaTemplate.send("fiscal.efos.batch-imported",event.getPartitionKey(),event.getPayloadJson()).get();
                event.setPublished(Instant.now());
            } catch (Exception ex) {
                if (event.getAttempts() >= 3) event.setPublished(Instant.now());
            }
        }
    }
}
