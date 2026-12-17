package ci.netwatch.model;

import java.time.Instant;

/** Sépare la disponibilité HTTP de l'état de la base de données. */
public record HealthResponse(String status, String backend, String database, Instant checkedAt) { }
