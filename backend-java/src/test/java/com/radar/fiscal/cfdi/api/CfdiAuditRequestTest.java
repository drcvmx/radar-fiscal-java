package com.radar.fiscal.cfdi.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class CfdiAuditRequestTest {
    @Test
    void acceptsRequestKeysUsedByCliExample() throws Exception {
        String json = "{\"items\":[{\"uuid\":\"11111111-1111-1111-1111-111111111111\","
            + "\"rfcEmisor\":\"AAA010101AAA\",\"rfcReceptor\":\"XAXX010101000\","
            + "\"total\":\"100.00\",\"metodoPago\":\"PPD\",\"tieneComplementoPago\":false}]}";

        CfdiAuditController.AuditRequest request = new ObjectMapper().readValue(json, CfdiAuditController.AuditRequest.class);

        assertEquals(1, request.invoices().size());
        assertEquals("11111111-1111-1111-1111-111111111111", request.invoices().get(0).cfdiUuid().toString());
        assertFalse(request.invoices().get(0).hasPaymentComplement());
    }
}