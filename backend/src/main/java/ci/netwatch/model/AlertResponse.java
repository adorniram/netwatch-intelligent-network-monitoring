package ci.netwatch.model;

import java.time.LocalDateTime;

/** Alerte réseau enregistrée, éventuellement liée à un appareil. */
public record AlertResponse(
        long id,
        String type,
        String severity,
        Long deviceId,
        String message,
        LocalDateTime occurredAtUtc,
        LocalDateTime acknowledgedAtUtc) { }
