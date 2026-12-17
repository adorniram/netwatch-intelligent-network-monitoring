package ci.netwatch.model;

import java.time.Instant;

/** Erreur JSON sans détails internes ni secrets de configuration. */
public record ApiError(Instant timestamp, int status, String error, String message) { }
