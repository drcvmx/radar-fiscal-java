package com.radar.fiscal.cfdi.infrastructure;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CfdiXmlParserTest {
    private final CfdiXmlParser parser = new CfdiXmlParser();

    @Test
    void extractsInvoiceFieldsFromCfdi40AndLeavesPpdComplementUndetermined() {
        CfdiXmlParser.ParsedCfdi parsed = parser.parse(xml("PPD", "I"));

        assertEquals("f18acb7e-78c1-4f3d-b8bd-9bd87f1374c4", parsed.uuid().toString());
        assertEquals("AAA010101AAA", parsed.rfcEmisor());
        assertEquals("XAXX010101000", parsed.rfcReceptor());
        assertEquals("123.45", parsed.total().toPlainString());
        assertEquals("PPD", parsed.metodoPago());
        assertEquals("I", parsed.tipoDeComprobante());
        assertNull(parsed.hasPaymentComplement());
    }

    @Test
    void marksPueComplementAsNotApplicable() {
        CfdiXmlParser.ParsedCfdi parsed = parser.parse(xml("PUE", "E"));

        assertFalse(parsed.hasPaymentComplement());
    }

    @Test
    void rejectsDoctypeAndExternalEntities() {
        String maliciousXml = "<!DOCTYPE x [<!ENTITY ext SYSTEM \"file:///etc/passwd\">]>" + xml("PUE", "I");

        assertThrows(IllegalArgumentException.class, () -> parser.parse(bytes(maliciousXml)));
    }

    @Test
    void rejectsPaymentCfdiUntilPaymentXmlBatchSupportExists() {
        assertThrows(IllegalArgumentException.class, () -> parser.parse(xml("PPD", "P")));
    }

    private ByteArrayInputStream xml(String metodoPago, String tipo) {
        return bytes("""
            <cfdi:Comprobante xmlns:cfdi="http://www.sat.gob.mx/cfd/4"
                xmlns:tfd="http://www.sat.gob.mx/TimbreFiscalDigital"
                Version="4.0" Total="123.45" MetodoPago="%s" TipoDeComprobante="%s">
              <cfdi:Emisor Rfc="AAA010101AAA"/>
              <cfdi:Receptor Rfc="XAXX010101000"/>
              <cfdi:Complemento>
                <tfd:TimbreFiscalDigital UUID="f18acb7e-78c1-4f3d-b8bd-9bd87f1374c4"/>
              </cfdi:Complemento>
            </cfdi:Comprobante>
            """.formatted(metodoPago, tipo));
    }

    private ByteArrayInputStream bytes(String value) {
        return new ByteArrayInputStream(value.getBytes(StandardCharsets.UTF_8));
    }
}