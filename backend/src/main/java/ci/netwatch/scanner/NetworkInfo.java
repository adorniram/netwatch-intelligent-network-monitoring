package ci.netwatch.scanner;

/**
 * Informations sur le réseau auquel ce PC est connecté.
 * Un "record" est une classe immuable : Java écrit pour nous le constructeur et les accesseurs.
 */
public record NetworkInfo(String interfaceName, int interfaceIndex, String localIp, String localMac,
                          int prefixLength, String cidr, String gatewayIp) {
}
