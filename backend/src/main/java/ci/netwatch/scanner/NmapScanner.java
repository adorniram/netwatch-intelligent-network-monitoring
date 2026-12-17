package ci.netwatch.scanner;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** Lance "nmap -sn" (découverte sans scan de ports) et transforme le résultat XML en liste d'appareils. */
public class NmapScanner {

    public List<Device> scan(String cidr) throws Exception {
        // -sn : découverte seulement | -oX - : résultat en XML sur la sortie standard
        Path output = Files.createTempFile("netwatch-nmap-", ".xml");
        try {
            Process p = new ProcessBuilder("nmap", "-sn", "-oX", "-", cidr)
                    .redirectOutput(output.toFile())
                    .redirectError(ProcessBuilder.Redirect.INHERIT)
                    .start();
            if (!p.waitFor(90, TimeUnit.SECONDS)) {
                p.destroyForcibly();
                throw new IOException("Le scan Nmap a dépassé 90 secondes.");
            }
            if (p.exitValue() != 0) {
                throw new IOException("Nmap a échoué (code " + p.exitValue()
                        + "). Vérifie Nmap, Npcap et l'interface réseau active.");
            }
            return parse(Files.readAllBytes(output));
        } finally {
            Files.deleteIfExists(output);
        }
    }

    List<Device> parse(byte[] xml) throws Exception {
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        // Bonne pratique de sécurité : on interdit au XML de charger des ressources externes (attaques XXE).
        factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
        factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        factory.setExpandEntityReferences(false);

        var doc = factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml));
        NodeList hosts = doc.getElementsByTagName("host");
        List<Device> devices = new ArrayList<>();

        for (int i = 0; i < hosts.getLength(); i++) {
            Element host = (Element) hosts.item(i);
            Element status = firstChild(host, "status");
            if (status == null || !"up".equals(status.getAttribute("state"))) {
                continue;
            }
            String ip = "", mac = "—", vendor = "Inconnu", name = "";

            NodeList addresses = host.getElementsByTagName("address");
            for (int j = 0; j < addresses.getLength(); j++) {
                Element a = (Element) addresses.item(j);
                if ("ipv4".equals(a.getAttribute("addrtype"))) {
                    ip = a.getAttribute("addr");
                } else if ("mac".equals(a.getAttribute("addrtype"))) {
                    mac = a.getAttribute("addr");
                    String v = a.getAttribute("vendor");
                    if (!v.isEmpty() && !v.equalsIgnoreCase("Unknown")) {
                        vendor = v;
                    }
                }
            }
            NodeList names = host.getElementsByTagName("hostname");
            if (names.getLength() > 0) {
                name = ((Element) names.item(0)).getAttribute("name");
            }
            if (!ip.isEmpty()) {
                devices.add(new Device(ip, mac, vendor, name));
            }
        }
        devices.sort(Comparator.comparingLong(d -> ipToLong(d.ip())));
        return devices;
    }

    private static Element firstChild(Element parent, String tag) {
        NodeList l = parent.getElementsByTagName(tag);
        return l.getLength() > 0 ? (Element) l.item(0) : null;
    }

    /** Pour trier 192.0.2.9 avant 192.0.2.10 (un tri alphabétique ferait l'inverse). */
    private static long ipToLong(String ip) {
        long r = 0;
        for (String part : ip.split("\\.")) {
            r = r * 256 + Integer.parseInt(part);
        }
        return r;
    }
}
