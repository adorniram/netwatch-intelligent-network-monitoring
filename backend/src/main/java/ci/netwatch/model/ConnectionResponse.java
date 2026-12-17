package ci.netwatch.model;

import java.time.LocalDateTime;

/** Événement de connexion d'un appareil découvert par NETWATCH. */
public record ConnectionResponse(
        long id,
        long deviceId,
        String ipAddress,
        String hostname,
        String detectedBy,
        LocalDateTime connectedAtUtc,
        LocalDateTime disconnectedAtUtc) { }
