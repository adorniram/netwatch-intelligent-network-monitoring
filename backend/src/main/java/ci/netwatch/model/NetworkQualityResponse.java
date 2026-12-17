package ci.netwatch.model;

import java.time.Instant;

/** Mesures récentes de latence et de perte vers la passerelle et Internet. */
public record NetworkQualityResponse(
        IcmpTargetMeasurement gateway,
        IcmpTargetMeasurement internet,
        String protocol,
        int probeCount,
        int intervalSeconds,
        int timeoutMs,
        Instant checkedAtUtc,
        String limitation) {
}
