package com.radar.fiscal.efos.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.radar.fiscal.efos.domain.EfosBatch;
import com.radar.fiscal.efos.domain.EfosRecord;
import com.radar.fiscal.efos.infrastructure.EfosBatchRepository;
import com.radar.fiscal.efos.infrastructure.EfosRecordRepository;
import com.radar.fiscal.shared.outbox.OutboxEvent;
import com.radar.fiscal.shared.outbox.OutboxEventRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.*;

@Service
public class EfosImportService {
    private final EfosBatchRepository batchRepository;
    private final EfosRecordRepository recordRepository;
    private final OutboxEventRepository outboxRepository;
    private final ObjectMapper objectMapper;

    @Value("${radar.efos.source-url}") private String sourceUrl;
    @Value("${radar.efos.charset:CP1252}") private String charsetName = "CP1252";
    @Value("${radar.efos.skip-header-lines:2}") private int skipHeaderLines = 2;

    public EfosImportService(EfosBatchRepository batchRepository, EfosRecordRepository recordRepository,
                             OutboxEventRepository outboxRepository, ObjectMapper objectMapper) {
        this.batchRepository=batchRepository; this.recordRepository=recordRepository;
        this.outboxRepository=outboxRepository; this.objectMapper=objectMapper;
    }

    @Transactional
    public ImportResult importNow(String requestedSourceUrl) {
        String url = requestedSourceUrl == null || requestedSourceUrl.isBlank() ? sourceUrl : requestedSourceUrl;
        try {
            HttpResponse<byte[]> response = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build()
                .send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() >= 300) throw new IllegalStateException("SAT respondió HTTP " + response.statusCode());

            ParsedBatch parsed = parse(response.body());
            List<ParsedRow> records = parsed.records();
            String sha256 = parsed.sha256();
            Optional<EfosBatch> existing = batchRepository.findBySha256(sha256);
            if (existing.isPresent()) return new ImportResult("SKIPPED", existing.get().getId(), existing.get().getRowCount(), sha256);

            EfosBatch batch = new EfosBatch(url, response.headers().firstValue("etag").orElse(null),
                response.headers().firstValue("last-modified").orElse(null), sha256);
            batchRepository.save(batch);

            int inserted = 0;
            for (ParsedRow row : records) {
                String recordHash = recordHash(row);
                Map<String,Object> raw = new LinkedHashMap<>();
                raw.put("rfc", row.rfc()); raw.put("nombre", row.name()); raw.put("situacion", row.status()); raw.put("fecha", row.dateText());
                try {
                    recordRepository.save(new EfosRecord(batch.getId(), row.rfc(), row.name(), row.status(), row.date(), recordHash,
                        objectMapper.writeValueAsString(raw)));
                    inserted++;
                } catch (Exception ex) { throw new RuntimeException("No se pudo serializar el registro 69-B", ex); }
            }
            batch.setRowCount(inserted);
            batchRepository.save(batch);

            String payload = "{\"batchId\":\"" + batch.getId() + "\",\"rowCount\":" + inserted + "}";
            outboxRepository.save(new OutboxEvent(batch.getId(), "EfosBatchImported", batch.getId().toString(), payload));
            return new ImportResult("IMPORTED", batch.getId(), inserted, sha256);
        } catch (Exception ex) {
            throw ex instanceof RuntimeException runtime ? runtime : new IllegalStateException("Error importando 69-B", ex);
        }
    }

    ParsedBatch parse(byte[] content) {
        Charset charset;
        try { charset = Charset.forName(charsetName); } catch (Exception ignored) { charset = Charset.forName("ISO-8859-1"); }
        String text = new String(content, charset);
        List<String> lines = text.lines().toList();
        if (lines.size() <= skipHeaderLines) throw new IllegalArgumentException("El CSV no contiene registros");

        String header = lines.subList(0, skipHeaderLines).stream().filter(l -> l.toLowerCase(Locale.ROOT).contains("rfc")).findFirst()
            .orElse(lines.get(skipHeaderLines));
        char delimiter = detectDelimiter(header);
        List<String> parsedHeader = parseLine(header, delimiter);
        if (parsedHeader.isEmpty()) throw new IllegalArgumentException("No se pudo interpretar el encabezado");

        List<String> headers = parsedHeader.stream().map(this::normalizeHeader).toList();
        int rfcIndex = findIndex(headers, "rfc");
        int nameIndex = findIndex(headers, "nombre", "razon", "contribuyente");
        int statusIndex = findIndex(headers, "situacion", "estado");
        int canonicalDateIndex = findIndex(headers, "fecha");
        int presumedPublicationIndex = findIndex(headers, "publicacionpaginasatpresuntos");
        int clearedPublicationIndex = findIndex(headers, "publicacionpaginasatdesvirtuados");
        int definitivePublicationIndex = findIndex(headers, "publicacionpaginasatdefinitivos");
        int favorablePublicationIndex = findIndex(headers, "publicacionpaginasatsentenciafavorable");
        if (rfcIndex < 0) throw new IllegalArgumentException("El CSV no contiene una columna RFC");

        List<String> canonicalRows = new ArrayList<>();
        List<ParsedRow> records = new ArrayList<>();
        int dataStart = Math.max(skipHeaderLines, lines.indexOf(header) + 1);
        for (int i=dataStart; i<lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            List<String> columns = parseLine(lines.get(i), delimiter);
            if (columns.size() <= rfcIndex) continue;
            String rfc = clean(columns.get(rfcIndex)).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
            if (!rfc.matches("[A-ZÑ&]{3,4}[0-9]{6}[A-Z0-9]{3}") && !rfc.matches("[A-ZÑ&]{3,4}[0-9]{6}")) continue;
            String name = nameIndex >= 0 && columns.size() > nameIndex ? clean(columns.get(nameIndex)) : null;
            String status = statusIndex >= 0 && columns.size() > statusIndex ? clean(columns.get(statusIndex)) : null;
            String canonicalDateText = canonicalDateIndex >= 0 && columns.size() > canonicalDateIndex ? clean(columns.get(canonicalDateIndex)) : null;
            int publicationIndex = switch (normalizeHeader(safe(status))) {
                case "presunto" -> presumedPublicationIndex;
                case "desvirtuado" -> clearedPublicationIndex;
                case "definitivo" -> definitivePublicationIndex;
                case "sentenciafavorable" -> favorablePublicationIndex;
                default -> -1;
            };
            String publicationDateText = publicationIndex >= 0 && columns.size() > publicationIndex
                ? clean(columns.get(publicationIndex)) : null;
            LocalDate date = parseDate(publicationDateText);
            String canonical = rfc + "|" + safe(name) + "|" + safe(status) + "|" + safe(canonicalDateText);
            canonicalRows.add(canonical);
            records.add(new ParsedRow(rfc, name, status, date, canonical));
        }

        Collections.sort(canonicalRows);
        String batchHash = sha256(String.join("\n", canonicalRows).getBytes(StandardCharsets.UTF_8));
        return new ParsedBatch(records, batchHash);
    }

    String recordHash(ParsedRow row) {
        return sha256(row.canonical().getBytes(StandardCharsets.UTF_8));
    }

    private char detectDelimiter(String line) {
        int comma=line.indexOf(','); int semicolon=line.indexOf(';'); int pipe=line.indexOf('|');
        if (semicolon>=0 && (comma<0 || semicolon<comma)) return ';';
        if (pipe>=0 && (comma<0 || pipe<comma)) return '|';
        return ',';
    }

    private List<String> parseLine(String line, char delimiter) {
        List<String> result=new ArrayList<>(); StringBuilder value=new StringBuilder(); boolean quoted=false;
        for (int i=0;i<line.length();i++) {
            char c=line.charAt(i);
            if (c=='"') quoted=!quoted;
            else if (c==delimiter && !quoted) { result.add(value.toString()); value.setLength(0); }
            else value.append(c);
        }
        result.add(value.toString()); return result;
    }

    private int findIndex(List<String> headers, String... terms) {
        for (int i=0;i<headers.size();i++) for (String term:terms) if (headers.get(i).contains(term)) return i;
        return -1;
    }
    private String normalizeHeader(String value) { return java.text.Normalizer.normalize(value.toLowerCase(Locale.ROOT), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^a-z0-9]+",""); }
    private String clean(String value) { return value == null ? "" : value.trim().replace("\uFEFF", ""); }
    private String safe(String value) { return value == null ? "" : value; }

    static LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) return null;
        String v=value.trim();
        try {
            if (v.matches("\\d{2}/\\d{2}/\\d{4}")) return LocalDate.of(Integer.parseInt(v.substring(6,10)),Integer.parseInt(v.substring(3,5)),Integer.parseInt(v.substring(0,2)));
            return LocalDate.parse(v);
        } catch (Exception ignored) { return null; }
    }

    private static String sha256(byte[] bytes) {
        try { MessageDigest digest=MessageDigest.getInstance("SHA-256"); StringBuilder result=new StringBuilder();
            for (byte b:digest.digest(bytes)) result.append(String.format(Locale.ROOT,"%02x",b)); return result.toString();
        } catch (Exception ex) { throw new IllegalStateException(ex); }
    }

    public record ImportResult(String status, UUID batchId, int rowCount, String sha256) {}
    record ParsedBatch(List<ParsedRow> records, String sha256) {}
    record ParsedRow(String rfc, String name, String status, LocalDate date, String canonical) {
        String dateText() { return date == null ? "" : date.toString(); }
    }
}
