package com.radar.fiscal.cfdi.infrastructure;

import org.springframework.stereotype.Component;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Component
public class CfdiXmlParser {
    private static final int MAX_XML_BYTES = 5 * 1024 * 1024;
    private static final String CFDI_3_NAMESPACE = "http://www.sat.gob.mx/cfd/3";
    private static final String CFDI_4_NAMESPACE = "http://www.sat.gob.mx/cfd/4";
    private static final String TIMBRE_NAMESPACE = "http://www.sat.gob.mx/TimbreFiscalDigital";

    public ParsedCfdi parse(InputStream input) {
        try {
            byte[] xml = input.readNBytes(MAX_XML_BYTES + 1);
            if (xml.length == 0) throw new IllegalArgumentException("El archivo XML está vacío");
            if (xml.length > MAX_XML_BYTES) throw new IllegalArgumentException("El XML excede el límite de 5 MB");

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");

            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(new DefaultHandler() {
                @Override
                public void error(SAXParseException ex) throws SAXException { throw ex; }
                @Override
                public void fatalError(SAXParseException ex) throws SAXException { throw ex; }
            });
            Document document = builder.parse(new ByteArrayInputStream(xml));
            Element root = document.getDocumentElement();
            String namespace = root.getNamespaceURI();
            if (!"Comprobante".equals(root.getLocalName())
                || !(CFDI_3_NAMESPACE.equals(namespace) || CFDI_4_NAMESPACE.equals(namespace))) {
                throw new IllegalArgumentException("El documento no tiene una raíz CFDI 3.3 o 4.0 válida");
            }

            String tipo = requiredAttribute(root, "TipoDeComprobante");
            if (!("I".equals(tipo) || "E".equals(tipo))) {
                throw new IllegalArgumentException("La carga XML individual solo admite CFDI de tipo I o E");
            }
            String metodoPago = requiredAttribute(root, "MetodoPago");
            if (!("PUE".equals(metodoPago) || "PPD".equals(metodoPago))) {
                throw new IllegalArgumentException("MetodoPago debe ser PUE o PPD");
            }

            Element emisor = exactlyOneDirectChild(root, namespace, "Emisor");
            Element receptor = exactlyOneDirectChild(root, namespace, "Receptor");
            String rfcEmisor = requiredAttribute(emisor, "Rfc").toUpperCase(Locale.ROOT);
            String rfcReceptor = requiredAttribute(receptor, "Rfc").toUpperCase(Locale.ROOT);
            BigDecimal total = new BigDecimal(requiredAttribute(root, "Total"));
            UUID uuid = readUuid(document);

            Boolean hasPaymentComplement = "PUE".equals(metodoPago) ? Boolean.FALSE : null;
            return new ParsedCfdi(uuid, rfcEmisor, rfcReceptor, total, metodoPago, tipo, hasPaymentComplement);
        } catch (IllegalArgumentException ex) {
            throw ex;
        } catch (IOException ex) {
            throw new IllegalArgumentException("No se pudo leer el archivo XML", ex);
        } catch (Exception ex) {
            throw new IllegalArgumentException("El archivo no contiene un XML CFDI válido", ex);
        }
    }

    private UUID readUuid(Document document) {
        var timbres = document.getElementsByTagNameNS(TIMBRE_NAMESPACE, "TimbreFiscalDigital");
        if (timbres.getLength() != 1 || !(timbres.item(0) instanceof Element timbre)) {
            throw new IllegalArgumentException("El CFDI debe contener exactamente un TimbreFiscalDigital");
        }
        return UUID.fromString(requiredAttribute(timbre, "UUID"));
    }

    private Element exactlyOneDirectChild(Element parent, String namespace, String localName) {
        List<Element> matches = new ArrayList<>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && namespace.equals(element.getNamespaceURI())
                && localName.equals(element.getLocalName())) {
                matches.add(element);
            }
        }
        if (matches.size() != 1) {
            throw new IllegalArgumentException("El CFDI debe contener exactamente un elemento " + localName);
        }
        return matches.get(0);
    }

    private String requiredAttribute(Element element, String name) {
        String value = element.getAttribute(name);
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Falta el atributo " + name + " en el CFDI");
        }
        return value.trim();
    }

    public record ParsedCfdi(UUID uuid, String rfcEmisor, String rfcReceptor, BigDecimal total,
                             String metodoPago, String tipoDeComprobante, Boolean hasPaymentComplement) {}
}