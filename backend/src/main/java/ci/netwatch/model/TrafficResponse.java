package ci.netwatch.model;

import java.time.LocalDateTime;

/** Mesure de trafic et débit calculé à partir des octets reçus/envoyés. */
public record TrafficResponse(
        long id,
        String scope,
        Long deviceId,
        long receivedBytes,
        long sentBytes,
        int intervalMs,
        double downloadMbps,
        double uploadMbps,
        LocalDateTime measuredAtUtc,
        String measurementSource) { }
