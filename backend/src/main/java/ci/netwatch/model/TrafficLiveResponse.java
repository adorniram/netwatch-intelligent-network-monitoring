package ci.netwatch.model;

/** État explicite lorsque le backend n'a encore enregistré aucune mesure réelle. */
public record TrafficLiveResponse(boolean available, TrafficResponse measurement, String message) { }
