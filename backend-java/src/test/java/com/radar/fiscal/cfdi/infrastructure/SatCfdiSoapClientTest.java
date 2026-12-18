package com.radar.fiscal.cfdi.infrastructure;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SatCfdiSoapClientTest {
    private HttpServer server;
    private final AtomicReference<String> responseBody = new AtomicReference<>();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private final AtomicReference<String> soapAction = new AtomicReference<>();
    private SatCfdiSoapClient client;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ConsultaCFDIService.svc", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            soapAction.set(exchange.getRequestHeaders().getFirst("SOAPAction"));
            byte[] body = responseBody.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "text/xml; charset=utf-8");
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        URI endpoint = URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/ConsultaCFDIService.svc");
        client = new SatCfdiSoapClient(endpoint, Duration.ofSeconds(3), HttpClient.newHttpClient());
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsConsultaAndMapsSatResponseFields() {
        responseBody.set("""
            <s:Envelope xmlns:s="http://schemas.xmlsoap.org/soap/envelope/">
              <s:Body><ConsultaResponse xmlns="http://tempuri.org/">
                <ConsultaResult xmlns:a="http://schemas.datacontract.org/2004/07/ConsultaCFDIService">
                  <a:CodigoEstatus>S - Comprobante obtenido satisfactoriamente.</a:CodigoEstatus>
                  <a:Estado>Vigente</a:Estado>
                  <a:EsCancelable>Cancelable sin aceptación</a:EsCancelable>
                  <a:EstatusCancelacion/>
                </ConsultaResult>
              </ConsultaResponse></s:Body>
            </s:Envelope>
            """);
        UUID uuid = UUID.fromString("f18acb7e-78c1-4f3d-b8bd-9bd87f1374c4");

        SatCfdiSoapClient.ConsultaResult result = client.consulta(uuid, "aaa010101aaa", "xaxx010101000", new java.math.BigDecimal("123.4500"));

        assertEquals("S - Comprobante obtenido satisfactoriamente.", result.codigoEstatus());
        assertEquals("Vigente", result.estado());
        assertEquals("Cancelable sin aceptación", result.esCancelable());
        assertNull(result.estatusCancelacion());
        assertEquals("\"http://tempuri.org/IConsultaCFDIService/Consulta\"", soapAction.get());
        assertTrue(requestBody.get().contains("?re=AAA010101AAA&amp;rr=XAXX010101000&amp;tt=000000000000000123.450000&amp;id="
            + uuid.toString().toUpperCase(Locale.ROOT)));
    }

    @Test
    void rejectsXmlWithDoctypeAndExternalEntity() {
        responseBody.set("<!DOCTYPE x [<!ENTITY ext SYSTEM \"file:///etc/passwd\">]><x>&ext;</x>");

        assertThrows(IllegalStateException.class, () -> client.consulta(UUID.randomUUID(),
            "AAA010101AAA", "XAXX010101000", java.math.BigDecimal.ONE));
    }
}