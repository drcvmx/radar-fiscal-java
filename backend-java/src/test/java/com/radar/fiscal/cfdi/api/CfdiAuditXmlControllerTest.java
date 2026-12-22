package com.radar.fiscal.cfdi.api;

import com.radar.fiscal.cfdi.application.CfdiAuditService;
import com.radar.fiscal.cfdi.infrastructure.CfdiXmlParser;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CfdiAuditXmlControllerTest {
    @Test
    void parsesUploadedXmlAndPassesExtractedInvoiceToAuditService() {
        CapturingAuditService auditService = new CapturingAuditService();
        CfdiAuditController controller = new CfdiAuditController(auditService, new CfdiXmlParser());
        String xml = """
            <cfdi:Comprobante xmlns:cfdi="http://www.sat.gob.mx/cfd/4"
                xmlns:tfd="http://www.sat.gob.mx/TimbreFiscalDigital"
                Version="4.0" Total="100.00" MetodoPago="PPD" TipoDeComprobante="I">
              <cfdi:Emisor Rfc="AAA010101AAA"/>
              <cfdi:Receptor Rfc="XAXX010101000"/>
              <cfdi:Complemento>
                <tfd:TimbreFiscalDigital UUID="11111111-1111-1111-1111-111111111111"/>
              </cfdi:Complemento>
            </cfdi:Comprobante>
            """;
        MockMultipartFile file = new MockMultipartFile("file", "invoice.xml", "application/xml",
            xml.getBytes(StandardCharsets.UTF_8));

        controller.createFromXml(file);

        assertEquals(List.of(new CfdiAuditService.InvoiceInput(
            UUID.fromString("11111111-1111-1111-1111-111111111111"), "AAA010101AAA", "XAXX010101000",
            new BigDecimal("100.00"), "PPD", null)), auditService.invoices);
    }

    private static class CapturingAuditService extends CfdiAuditService {
        private List<InvoiceInput> invoices;

        private CapturingAuditService() {
            super(null, null, null, null);
        }

        @Override
        public AuditResult audit(List<InvoiceInput> invoices) {
            this.invoices = invoices;
            return null;
        }
    }
}