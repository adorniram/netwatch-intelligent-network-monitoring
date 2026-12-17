package ci.netwatch.model;

import java.time.LocalDateTime;

/** Représentation publique d'un appareil ; fabricant et type restent des estimations. */
public record DeviceResponse(
        long id,
        String ipAddress,
        String macAddress,
        String hostname,
        String vendorEstimated,
        String deviceTypeEstimated,
        boolean online,
        LocalDateTime firstSeenUtc,
        LocalDateTime lastSeenUtc) { }
