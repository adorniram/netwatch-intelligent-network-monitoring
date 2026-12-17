package ci.netwatch.scanner;

/** Un appareil détecté sur le réseau. */
public record Device(String ip, String mac, String vendor, String hostname) {
}