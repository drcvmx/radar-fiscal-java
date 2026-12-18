package com.radar.fiscal.cfdi.api;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.radar.fiscal.cfdi.application.CfdiAuditService;
import com.radar.fiscal.cfdi.infrastructure.CfdiXmlParser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.lang.NonNull;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/cfdi/audits")
public class CfdiAuditController {
    private static final String RFC_PATTERN = "[A-Z&Ñ]{3,4}[0-9]{6}[A-Z0-9]{3}";

    private final CfdiAuditService auditService;
    private final CfdiXmlParser xmlParser;

    public CfdiAuditController(CfdiAuditService auditService, CfdiXmlParser xmlParser) {
        this.auditService = auditService;
        this.xmlParser = xmlParser;
    }

    @PostMapping
    public CfdiAuditService.AuditResult create(@Valid @RequestBody AuditRequest request) {
        List<CfdiAuditService.InvoiceInput> invoices = request.invoices().stream()
            .map(invoice -> new CfdiAuditService.InvoiceInput(invoice.cfdiUuid(), invoice.rfcEmisor(), invoice.rfcReceptor(),
                invoice.total(), invoice.metodoPago(), invoice.hasPaymentComplement()))
            .toList();
        return auditService.audit(invoices);
    }

    @PostMapping(path = "/xml", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CfdiAuditService.AuditResult createFromXml(@RequestPart("file") MultipartFile file) {
        if (file.isEmpty()) throw new IllegalArgumentException("El archivo XML está vacío");
        CfdiXmlParser.ParsedCfdi parsed;
        try (var input = file.getInputStream()) {
            parsed = xmlParser.parse(input);
        } catch (IOException ex) {
            throw new IllegalArgumentException("No se pudo leer el archivo XML CFDI", ex);
        }
        CfdiAuditService.InvoiceInput invoice = new CfdiAuditService.InvoiceInput(parsed.uuid(), parsed.rfcEmisor(),
            parsed.rfcReceptor(), parsed.total(), parsed.metodoPago(), parsed.hasPaymentComplement());
        return auditService.audit(List.of(invoice));
    }

    @GetMapping("/{jobId}")
    public CfdiAuditService.AuditResult get(@PathVariable @NonNull UUID jobId) {
        return auditService.get(jobId);
    }

    public record AuditRequest(@JsonAlias("items") @NotEmpty @Size(max = 20) List<@Valid InvoiceRequest> invoices) {}

    public record InvoiceRequest(
        @JsonAlias("uuid") @NotNull UUID cfdiUuid,
        @NotBlank @Pattern(regexp = RFC_PATTERN) String rfcEmisor,
        @NotBlank @Pattern(regexp = RFC_PATTERN) String rfcReceptor,
        @NotNull @DecimalMin("0.0") BigDecimal total,
        @NotBlank @Pattern(regexp = "PUE|PPD") String metodoPago,
        @JsonAlias("tieneComplementoPago") boolean hasPaymentComplement
    ) {}
}