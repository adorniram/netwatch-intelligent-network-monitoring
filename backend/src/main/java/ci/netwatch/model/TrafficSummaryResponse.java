package ci.netwatch.model;

/** Totaux historiques du trafic réellement mesuré sur le PC local. */
public record TrafficSummaryResponse(
        int periodHours,
        long receivedBytes,
        long sentBytes,
        long measurementCount) { }
