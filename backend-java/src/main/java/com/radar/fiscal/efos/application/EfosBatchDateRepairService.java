package com.radar.fiscal.efos.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.radar.fiscal.efos.application.EfosImportService.ParsedBatch;
import com.radar.fiscal.efos.application.EfosImportService.ParsedRow;
import com.radar.fiscal.efos.domain.EfosBatch;
import com.radar.fiscal.efos.domain.EfosRecord;
import com.radar.fiscal.efos.infrastructure.EfosBatchRepository;
import com.radar.fiscal.efos.infrastructure.EfosRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.lang.NonNull;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class EfosBatchDateRepairService {
    private static final String SAT_CSV_HOST = "wu1agsprosta001.blob.core.windows.net";

    private final EfosBatchRepository batchRepository;
    private final EfosRecordRepository recordRepository;
    private final EfosImportService importService;
    private final ObjectMapper objectMapper;

    public EfosBatchDateRepairService(EfosBatchRepository batchRepository, EfosRecordRepository recordRepository,
                                      EfosImportService importService, ObjectMapper objectMapper) {
        this.batchRepository = batchRepository;
        this.recordRepository = recordRepository;
        this.importService = importService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public RepairResult repair(@NonNull UUID batchId, boolean apply) {
        EfosBatch batch = batchRepository.findById(batchId)
            .orElseThrow(() -> new IllegalArgumentException("No existe el batch " + batchId));
        URI source = URI.create(batch.getSourceUrl());
        if (!"https".equalsIgnoreCase(source.getScheme()) || !SAT_CSV_HOST.equalsIgnoreCase(source.getHost())) {
            throw new IllegalArgumentException("La reparación sólo admite el CSV oficial del SAT");
        }

        HttpRequest request = HttpRequest.newBuilder(source).timeout(Duration.ofSeconds(60)).GET().build();
        HttpResponse<byte[]> response;
        try {
            response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo descargar nuevamente el CSV oficial", ex);
        }
        if (response.statusCode() != 200) {
            throw new IllegalStateException("El SAT respondió HTTP " + response.statusCode());
        }

        ParsedBatch parsed = importService.parse(response.body());
        if (!batch.getSha256().equals(parsed.sha256())) {
            throw new IllegalStateException("El hash del CSV actual no coincide con el batch; no se modificó ningún registro");
        }
        if (parsed.records().size() != batch.getRowCount()) {
            throw new IllegalStateException("El número de filas parseadas no coincide con el batch; no se modificó ningún registro");
        }

        List<EfosRecord> databaseRows = recordRepository.findByBatchId(batchId);
        if (databaseRows.size() != batch.getRowCount()) {
            throw new IllegalStateException("El número de filas almacenadas no coincide con el batch; no se modificó ningún registro");
        }

        Map<String, EfosRecord> rowsByHash = new HashMap<>();
        for (EfosRecord databaseRow : databaseRows) {
            if (rowsByHash.put(databaseRow.getRecordHash(), databaseRow) != null) {
                throw new IllegalStateException("Hay record_hash duplicados en el batch; no se modificó ningún registro");
            }
        }

        Set<String> parsedHashes = new HashSet<>();
        List<RepairUpdate> updates = new ArrayList<>();
        int sourceRowsWithDate = 0;
        int alreadyCorrect = 0;
        for (ParsedRow sourceRow : parsed.records()) {
            String recordHash = importService.recordHash(sourceRow);
            if (!parsedHashes.add(recordHash)) {
                throw new IllegalStateException("El CSV contiene record_hash duplicados; no se modificó ningún registro");
            }
            EfosRecord databaseRow = rowsByHash.get(recordHash);
            if (databaseRow == null) {
                throw new IllegalStateException("No se encontró una fila exacta para record_hash " + recordHash);
            }
            if (sourceRow.date() == null) continue;
            sourceRowsWithDate++;
            if (databaseRow.getFechaPublicacion() != null) {
                if (!databaseRow.getFechaPublicacion().equals(sourceRow.date())) {
                    throw new IllegalStateException("Una fecha existente contradice el CSV; no se modificó ningún registro");
                }
                alreadyCorrect++;
            } else {
                updates.add(new RepairUpdate(databaseRow, sourceRow.date(), repairedJson(databaseRow, sourceRow)));
            }
        }
        if (parsedHashes.size() != rowsByHash.size()) {
            throw new IllegalStateException("Los conjuntos de hashes de CSV y base de datos no coinciden");
        }

        if (apply && !updates.isEmpty()) {
            List<EfosRecord> recordsToSave = new ArrayList<>();
            for (RepairUpdate update : updates) {
                update.record().setFechaPublicacion(update.date());
                update.record().setRawJson(update.rawJson());
                recordsToSave.add(Objects.requireNonNull(update.record()));
            }
            recordRepository.saveAll(Objects.requireNonNull(recordsToSave));
        }

        return new RepairResult(batchId, apply, batch.getSha256(), batch.getRowCount(), databaseRows.size(),
            parsedHashes.size(), sourceRowsWithDate, alreadyCorrect, updates.size(), apply ? updates.size() : 0);
    }

    private String repairedJson(EfosRecord databaseRow, ParsedRow sourceRow) {
        try {
            ObjectNode raw = (ObjectNode) objectMapper.readTree(databaseRow.getRawJson());
            raw.put("fecha", sourceRow.date().toString());
            return objectMapper.writeValueAsString(raw);
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo preparar raw_json para " + databaseRow.getRecordHash(), ex);
        }
    }

    private record RepairUpdate(EfosRecord record, java.time.LocalDate date, String rawJson) {}

    public record RepairResult(UUID batchId, boolean applied, String verifiedSha256, int expectedRows,
                               int databaseRows, int matchedRecordHashes, int sourceRowsWithDate,
                               int alreadyCorrect, int updatesRequired, int rowsUpdated) {}
}