package com.radar.fiscal.cfdi.application;

import com.radar.fiscal.cfdi.domain.CfdiAuditItem;
import com.radar.fiscal.cfdi.domain.CfdiAuditJob;
import com.radar.fiscal.cfdi.infrastructure.CfdiAuditItemRepository;
import com.radar.fiscal.cfdi.infrastructure.CfdiAuditJobRepository;
import com.radar.fiscal.cfdi.infrastructure.SatCfdiSoapClient;
import org.springframework.stereotype.Service;
import org.springframework.lang.NonNull;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class CfdiAuditService {
    private static final int MAX_INVOICES_PER_REQUEST = 20;

    private final CfdiAuditJobRepository jobRepository;
    private final CfdiAuditItemRepository itemRepository;
    private final SatCfdiSoapClient satClient;
    private final CfdiAdmissionService admissionService;

    public CfdiAuditService(CfdiAuditJobRepository jobRepository, CfdiAuditItemRepository itemRepository,
                            SatCfdiSoapClient satClient, CfdiAdmissionService admissionService) {
        this.jobRepository = jobRepository;
        this.itemRepository = itemRepository;
        this.satClient = satClient;
        this.admissionService = admissionService;
    }

    public AuditResult audit(List<InvoiceInput> invoices) {
        if (invoices.isEmpty() || invoices.size() > MAX_INVOICES_PER_REQUEST) {
            throw new IllegalArgumentException("La auditoría debe contener entre 1 y 20 CFDI");
        }
        Set<UUID> uuids = new HashSet<>();
        for (InvoiceInput invoice : invoices) {
            if (!uuids.add(invoice.cfdiUuid())) throw new IllegalArgumentException("La solicitud contiene UUID duplicados");
        }

        CfdiAdmissionService.Permit permit = admissionService.acquire();
        try {
            CfdiAuditJob job = jobRepository.save(new CfdiAuditJob(invoices.size()));
            int successful = 0;
            int failed = 0;
            for (InvoiceInput invoice : invoices) {
                CfdiAuditItem item = itemRepository.save(new CfdiAuditItem(job.getId(), invoice.cfdiUuid(),
                    invoice.rfcEmisor(), invoice.rfcReceptor(), invoice.total(), invoice.metodoPago(),
                    invoice.hasPaymentComplement()));
                try {
                    if (!permit.withinBudget()) {
                        item.markFailed("Presupuesto temporal del lote CFDI agotado");
                        failed++;
                    } else {
                        SatCfdiSoapClient.ConsultaResult result = satClient.consulta(invoice.cfdiUuid(), invoice.rfcEmisor(),
                            invoice.rfcReceptor(), invoice.total());
                        item.applySatResult(result.codigoEstatus(), result.estado(), result.esCancelable(), result.estatusCancelacion());
                        successful++;
                    }
                } catch (Exception ex) {
                    item.markFailed(ex.getMessage() == null ? "Error consultando SAT" : ex.getMessage());
                    failed++;
                }
                itemRepository.save(item);
            }
            job.complete(successful, failed);
            jobRepository.save(job);
            return new AuditResult(job, itemRepository.findByJobIdOrderByCreatedAtAsc(job.getId()));
        } finally {
            permit.release();
        }
    }

    public AuditResult get(@NonNull UUID jobId) {
        CfdiAuditJob job = jobRepository.findById(jobId)
            .orElseThrow(() -> new IllegalArgumentException("No existe la auditoría CFDI " + jobId));
        return new AuditResult(job, itemRepository.findByJobIdOrderByCreatedAtAsc(jobId));
    }

    public record InvoiceInput(UUID cfdiUuid, String rfcEmisor, String rfcReceptor,
                               java.math.BigDecimal total, String metodoPago, Boolean hasPaymentComplement) {}
    public record AuditResult(CfdiAuditJob job, List<CfdiAuditItem> items) {}
}