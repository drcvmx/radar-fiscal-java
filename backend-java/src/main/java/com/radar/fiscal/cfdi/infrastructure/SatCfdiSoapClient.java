package com.radar.fiscal.cfdi.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;
import org.xml.sax.InputSource;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;

@Component
public class SatCfdiSoapClient {
    private static final String SOAP_ACTION = "http://tempuri.org/IConsultaCFDIService/Consulta";
    private static final String SOAP_ENVELOPE = "http://schemas.xmlsoap.org/soap/envelope/";
    private static final String SERVICE_NAMESPACE = "http://tempuri.org/";

    private final URI endpoint;
    private final Duration timeout;
    private final HttpClient httpClient;

    @Autowired
    public SatCfdiSoapClient(
        @Value("${radar.cfdi.sat-url:https://consultaqr.facturaelectronica.sat.gob.mx/ConsultaCFDIService.svc}") String endpoint,
        @Value("${radar.cfdi.timeout:PT15S}") Duration timeout
    ) {
        this(URI.create(endpoint), timeout, HttpClient.newBuilder().connectTimeout(timeout).build());
    }

    SatCfdiSoapClient(URI endpoint, Duration timeout, HttpClient httpClient) {
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.httpClient = httpClient;
    }

    public ConsultaResult consulta(UUID uuid, String rfcEmisor, String rfcReceptor, BigDecimal total) {
        String expression = "?re=" + rfcEmisor.toUpperCase(Locale.ROOT)
            + "&rr=" + rfcReceptor.toUpperCase(Locale.ROOT)
            + "&tt=" + formatTotal(total)
            + "&id=" + uuid.toString().toUpperCase(Locale.ROOT);
        HttpRequest request = HttpRequest.newBuilder(endpoint)
            .timeout(timeout)
            .header("Content-Type", "text/xml; charset=utf-8")
            .header("SOAPAction", "\"" + SOAP_ACTION + "\"")
            .POST(HttpRequest.BodyPublishers.ofString(buildEnvelope(expression)))
            .build();
        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IllegalStateException("El SAT respondió HTTP " + response.statusCode());
            }
            return parseResponse(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Consulta SOAP al SAT interrumpida", ex);
        } catch (Exception ex) {
            if (ex instanceof IllegalStateException stateException) throw stateException;
            throw new IllegalStateException("No se pudo consultar el CFDI en el SAT", ex);
        }
    }

    private String formatTotal(BigDecimal total) {
        BigDecimal normalized = total.setScale(6, RoundingMode.UNNECESSARY);
        String value = normalized.toPlainString();
        int decimalPoint = value.indexOf('.');
        int integerDigits = decimalPoint < 0 ? value.length() : decimalPoint;
        if (total.signum() < 0 || integerDigits > 18) {
            throw new IllegalArgumentException("El total debe caber en 18 dígitos enteros y no puede ser negativo");
        }
        return "0".repeat(18 - integerDigits) + value;
    }

    private String buildEnvelope(String expression) {
        try {
            StringWriter output = new StringWriter();
            XMLStreamWriter xml = XMLOutputFactory.newFactory().createXMLStreamWriter(output);
            xml.writeStartDocument("UTF-8", "1.0");
            xml.writeStartElement("soapenv", "Envelope", SOAP_ENVELOPE);
            xml.writeNamespace("soapenv", SOAP_ENVELOPE);
            xml.writeNamespace("tem", SERVICE_NAMESPACE);
            xml.writeStartElement("soapenv", "Body", SOAP_ENVELOPE);
            xml.writeStartElement("tem", "Consulta", SERVICE_NAMESPACE);
            xml.writeStartElement("tem", "expresionImpresa", SERVICE_NAMESPACE);
            xml.writeCharacters(expression);
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndElement();
            xml.writeEndDocument();
            xml.close();
            return output.toString();
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo construir la solicitud SOAP", ex);
        }
    }

    private ConsultaResult parseResponse(String responseBody) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException ex) throws SAXException { throw ex; }
                @Override
                public void fatalError(SAXParseException ex) throws SAXException { throw ex; }
            });
            Document document = builder.parse(new InputSource(new StringReader(responseBody)));
            String fault = value(document, "Fault");
            if (fault != null) throw new IllegalStateException("El servicio SOAP del SAT devolvió un Fault");
            return new ConsultaResult(
                value(document, "CodigoEstatus"),
                value(document, "Estado"),
                value(document, "EsCancelable"),
                value(document, "EstatusCancelacion")
            );
        } catch (Exception ex) {
            if (ex instanceof IllegalStateException stateException) throw stateException;
            throw new IllegalStateException("Respuesta SOAP del SAT inválida", ex);
        }
    }

    private String value(Document document, String localName) {
        NodeList nodes = document.getElementsByTagNameNS("*", localName);
        if (nodes.getLength() == 0) return null;
        String text = nodes.item(0).getTextContent();
        return text == null || text.isBlank() ? null : text.trim();
    }

    public record ConsultaResult(String codigoEstatus, String estado, String esCancelable, String estatusCancelacion) {}
}