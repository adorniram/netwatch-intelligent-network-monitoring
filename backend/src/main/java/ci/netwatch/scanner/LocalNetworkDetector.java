package ci.netwatch.scanner;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/** Trouve l'adresse IP de ce PC, son réseau (CIDR) et la passerelle (le routeur). */
public class LocalNetworkDetector {

    public NetworkInfo detect() throws IOException {
        InetAddress local = findLocalAddress();
        NetworkInterface nic = NetworkInterface.getByInetAddress(local);
        if (nic == null) {
            throw new IOException("Carte réseau introuvable pour " + local.getHostAddress());
        }

        int prefix = nic.getInterfaceAddresses().stream()
                .filter(ia -> ia.getAddress().equals(local))
                .findFirst()
                .orElseThrow(() -> new IOException("Masque introuvable"))
                .getNetworkPrefixLength();

        int network = toInt(local) & maskOf(prefix);
        String cidr = fmt(network) + "/" + prefix;

        return new NetworkInfo(nic.getDisplayName(), nic.getIndex(), local.getHostAddress(), macOf(nic),
                prefix, cidr, findGateway(network));
    }

    /**
     * Astuce réseau : connecter un socket UDP n'envoie AUCUN paquet.
     * Cela demande seulement au système : "par quelle adresse sortirais-tu pour joindre 8.8.8.8 ?"
     * On obtient ainsi l'IP de la vraie carte Wi-Fi, pas celle de VirtualBox ou d'une carte inactive.
     */
    private InetAddress findLocalAddress() throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(InetAddress.getByName("8.8.8.8"), 53);
            return socket.getLocalAddress();
        }
    }

    /** Demande à Windows (PowerShell) la route par défaut. Plan B : la première adresse du réseau (x.x.x.1). */
    private String findGateway(int network) {
        try {
            Process p = new ProcessBuilder("powershell", "-NoProfile", "-Command",
                    "(Get-NetRoute -DestinationPrefix '0.0.0.0/0' | Sort-Object RouteMetric | Select-Object -First 1).NextHop")
                    .redirectErrorStream(true)
                    .start();
            String out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            p.waitFor(5, TimeUnit.SECONDS);
            if (out.matches("\\d{1,3}(\\.\\d{1,3}){3}")) {
                return out;
            }
        } catch (Exception ignored) {
            // on passe au plan B
        }
        return fmt(network + 1);
    }

    private static String macOf(NetworkInterface nic) throws IOException {
        byte[] mac = nic.getHardwareAddress();
        if (mac == null) {
            return "—";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < mac.length; i++) {
            sb.append(i > 0 ? ":" : "").append(String.format("%02X", mac[i]));
        }
        return sb.toString();
    }

    /** 24 -> 255.255.255.0 sous forme d'entier : 24 bits à 1 suivis de 8 bits à 0. */
    private static int maskOf(int prefix) {
        return prefix == 0 ? 0 : -1 << (32 - prefix);
    }

    private static int toInt(InetAddress ip) {
        byte[] b = ip.getAddress();
        return ((b[0] & 0xFF) << 24) | ((b[1] & 0xFF) << 16) | ((b[2] & 0xFF) << 8) | (b[3] & 0xFF);
    }

    private static String fmt(int v) {
        return ((v >>> 24) & 0xFF) + "." + ((v >>> 16) & 0xFF) + "." + ((v >>> 8) & 0xFF) + "." + (v & 0xFF);
    }
}
