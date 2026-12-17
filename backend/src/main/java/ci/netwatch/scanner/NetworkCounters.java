package ci.netwatch.scanner;

/** Totaux cumulés de données reçues et envoyées par une interface. */
public record NetworkCounters(long receivedBytes, long sentBytes) { }
