package ci.netwatch.model;

/** Résultat courant des sondes ICMP envoyées vers une cible. */
public record IcmpTargetMeasurement(
        String targetName,
        String targetAddress,
        String state,
        int probesSent,
        int probesReceived,
        Double packetLossPercent,
        Double averageLatencyMs,
        Double minimumLatencyMs,
        Double maximumLatencyMs) {
}
