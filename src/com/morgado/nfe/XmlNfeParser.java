package com.morgado.nfe;

import com.morgado.nfe.Models.ItemNfe;
import com.morgado.nfe.Models.NotaFiscal;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class XmlNfeParser {
    private static final String NS = "http://www.portalfiscal.inf.br/nfe";

    private XmlNfeParser() {}

    public static NotaFiscal parse(Path xmlPath) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc = builder.parse(xmlPath.toFile());
        doc.getDocumentElement().normalize();

        Element ide = first(doc, "ide");
        Element emit = first(doc, "emit");
        Element icmsTot = first(doc, "ICMSTot");

        String chave = text(doc, "chNFe");
        if (chave.isBlank()) {
            Element inf = first(doc, "infNFe");
            if (inf != null) {
                chave = inf.getAttribute("Id").replaceFirst("^NFe", "");
            }
        }

        List<ItemNfe> itens = new ArrayList<>();
        NodeList detNodes = doc.getElementsByTagNameNS(NS, "det");
        if (detNodes.getLength() == 0) {
            detNodes = doc.getElementsByTagName("det");
        }
        for (int i = 0; i < detNodes.getLength(); i++) {
            Element det = (Element) detNodes.item(i);
            Element prod = first(det, "prod");
            Element icms = first(det, "ICMS");
            Element ipi = first(det, "IPI");
            itens.add(new ItemNfe(
                    text(prod, "cProd"),
                    text(prod, "xProd"),
                    text(prod, "NCM"),
                    text(prod, "CFOP"),
                    decimal(prod, "qCom"),
                    decimal(prod, "vUnCom"),
                    decimal(prod, "vProd"),
                    decimal(icms, "pICMS"),
                    decimal(icms, "vICMS"),
                    decimal(ipi, "pIPI"),
                    decimal(ipi, "vIPI"),
                    text(prod, "xPed")
            ));
        }

        String dhEmi = text(ide, "dhEmi");
        String dataEmissao = dhEmi.length() >= 10 ? dhEmi.substring(0, 10) : dhEmi;

        return new NotaFiscal(
                xmlPath.getFileName().toString(),
                chave,
                text(ide, "nNF"),
                text(ide, "serie"),
                dataEmissao,
                text(emit, "CNPJ"),
                text(emit, "xNome"),
                decimal(icmsTot, "vProd"),
                decimal(icmsTot, "vIPI"),
                decimal(icmsTot, "vFrete"),
                decimal(icmsTot, "vDesc"),
                decimal(icmsTot, "vICMS"),
                decimal(icmsTot, "vNF"),
                itens
        );
    }

    private static Element first(Document doc, String tag) {
        NodeList list = doc.getElementsByTagNameNS(NS, tag);
        if (list.getLength() == 0) list = doc.getElementsByTagName(tag);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    private static Element first(Element parent, String tag) {
        if (parent == null) return null;
        NodeList list = parent.getElementsByTagNameNS(NS, tag);
        if (list.getLength() == 0) list = parent.getElementsByTagName(tag);
        return list.getLength() > 0 ? (Element) list.item(0) : null;
    }

    private static String text(Element parent, String tag) {
        Element el = first(parent, tag);
        return el == null ? "" : el.getTextContent().trim();
    }

    private static String text(Document doc, String tag) {
        Element el = first(doc, tag);
        return el == null ? "" : el.getTextContent().trim();
    }

    private static BigDecimal decimal(Element parent, String tag) {
        String t = text(parent, tag);
        return t.isBlank() ? BigDecimal.ZERO : new BigDecimal(t);
    }
}
