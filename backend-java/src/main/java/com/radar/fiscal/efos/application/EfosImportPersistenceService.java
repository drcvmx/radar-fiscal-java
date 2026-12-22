package com.radar.fiscal.efos.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.fiscal.efos.domain.EfosBatch;
import com.radar.fiscal.efos.domain.EfosRecord;
import com.radar.fiscal.efos.infrastructure.EfosBatchRepository;
import com.radar.fiscal.efos.infrastructure.EfosRecordRepository;
import com.radar.fiscal.shared.outbox.OutboxEvent;
import com.radar.fiscal.shared.outbox.OutboxEventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class EfosImportPersistenceService {
    private final EfosBatchRepository batchRepository;
    private final EfosRecordRepository recordRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    public EfosImportPersistenceService(EfosBatchRepository batchRepository, EfosRecordRepository recordRepository,
                                        OutboxEventRepository outboxRepository, ObjectMapper objectMapper) {
        this.batchRepository = batchRepository;
        this.recordRepository = recordRepository;
        this.outboxRepository = outboxRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public EfosImportService.ImportResult persist(String sourceUrl, String etag, String lastModified,
                                                   String sha256, List<PersistedRow> rows) {
        Optional<EfosBatch> existing = batchRepository.findBySha256(sha256);
        if (existing.isPresent()) {
            return new EfosImportService.ImportResult("SKIPPED", existing.get().getId(), existing.get().getRowCount(), sha256);
        }

        EfosBatch batch = new EfosBatch(sourceUrl, etag, lastModified, sha256);
        batchRepository.save(batch);

        int inserted = 0;
        for (PersistedRow row : rows) {
            Map<String, Object> raw = new LinkedHashMap<>();
            raw.put("rfc", row.rfc());
            raw.put("nombre", row.name());
            raw.put("situacion", row.status());
            raw.put("fecha", row.date());
            try {
                recordRepository.save(new EfosRecord(batch.getId(), row.rfc(), row.name(), row.status(), row.date(),
                    sha256(row.canonical()), objectMapper.writeValueAsString(raw)));
                inserted++;
            } catch (Exception ex) {
                throw new RuntimeException("No se pudo serializar el registro 69-B", ex);
            }
        }

        batch.setRowCount(inserted);
        batchRepository.save(batch);
        String payload = "{\"batchId\":\"" + batch.getId() + "\",\"rowCount\":" + inserted + "}";
        outboxRepository.save(new OutboxEvent(batch.getId(), "EfosBatchImported", batch.getId().toString(), payload));
        return new EfosImportService.ImportResult("IMPORTED", batch.getId(), inserted, sha256);
    }

    private static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            StringBuilder result = new StringBuilder();
            for (byte b : digest.digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
                result.append(String.format(Locale.ROOT, "%02x", b));
            }
            return result.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record PersistedRow(String rfc, String name, String status, LocalDate date, String canonical) {}
}
