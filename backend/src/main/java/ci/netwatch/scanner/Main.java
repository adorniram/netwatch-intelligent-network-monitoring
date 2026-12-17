package ci.netwatch.scanner;

import java.util.List;

/** Phase 3 : affichage console de la découverte réseau. */
public class Main {

    private static final int WIDTH = 38; // largeur intérieure du cadre

    public static void main(String[] args) {
        try {
            NetworkInfo net = new LocalNetworkDetector().detect();
            System.out.println("Analyse du réseau " + net.cidr() + " en cours...");
            List<Device> devices = new NmapScanner().scan(net.cidr());
            afficher(net, devices);
        } catch (Exception e) {
            System.err.println("Erreur : " + e.getMessage());
            System.exit(1);
        }
    }

    private static void afficher(NetworkInfo net, List<Device> devices) {
        System.out.println();
        System.out.println("╔" + "═".repeat(WIDTH) + "╗");
        System.out.println(ligne("           NETWATCH"));
        System.out.println(ligne("       NETWORK DISCOVERY"));
        System.out.println("╠" + "═".repeat(WIDTH) + "╣");
        System.out.println(ligne(""));
        System.out.println(ligne("Réseau : " + net.cidr()));
        System.out.println(ligne("Passerelle : " + net.gatewayIp()));
        System.out.println(ligne("Ton PC : " + net.localIp()));
        System.out.println(ligne(""));
        System.out.println(ligne("Appareils détectés : " + devices.size()));
        System.out.println(ligne(""));
        for (Device d : devices) {
            System.out.println(ligne(String.format("✓ %-15s %s", d.ip(), role(d, net))));
        }
        System.out.println(ligne(""));
        System.out.println(ligne("Analyse terminée"));
        System.out.println("╚" + "═".repeat(WIDTH) + "╝");

        System.out.println();
        System.out.printf("%-16s %-18s %-14s %s%n", "Adresse IP", "Adresse MAC", "Fabricant", "Nom");
        for (Device d : devices) {
            String mac = d.ip().equals(net.localIp()) ? net.localMac() : d.mac();
            System.out.printf("%-16s %-18s %-14s %s%n", d.ip(), mac, d.vendor(), d.hostname());
        }
    }

    /** Le rôle est déduit de l'IP : c'est sûr pour le routeur et ce PC, inconnu pour les autres. */
    private static String role(Device d, NetworkInfo net) {
        if (d.ip().equals(net.gatewayIp())) return "Routeur";
        if (d.ip().equals(net.localIp())) return "Ce PC";
        return "Appareil";
    }

    private static String ligne(String texte) {
        String t = " " + texte;
        if (t.length() > WIDTH) t = t.substring(0, WIDTH);
        return "║" + t + " ".repeat(WIDTH - t.length()) + "║";
    }
}
