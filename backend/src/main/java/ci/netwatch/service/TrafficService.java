package ci.netwatch.service;

import ci.netwatch.model.TrafficLiveResponse;
import ci.netwatch.model.TrafficResponse;
import ci.netwatch.model.TrafficSummaryResponse;
import ci.netwatch.repository.TrafficRepository;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.stereotype.Service;

/** Fournit le dernier débit local disponible et un historique borné. */
@Service
public class TrafficService {

    private static final int DEFAULT_HISTORY_LIMIT = 60;
    private static final int MAX_HISTORY_LIMIT = 1_000;
    private static final int MAX_SUMMARY_HOURS = 24 * 30;
    private final TrafficRepository repository;

    public TrafficService(TrafficRepository repository) {
        this.repository = repository;
    }

    public TrafficLiveResponse getLive() {
        return repository.findLatestLocal()
                .map(measurement -> new TrafficLiveResponse(true, measurement, null))
                .orElseGet(() -> new TrafficLiveResponse(false, null,
                        "Aucune mesure réelle n'a encore été enregistrée."));
    }

    public List<TrafficResponse> getHistory(Integer requestedLimit) {
        int limit = requestedLimit == null ? DEFAULT_HISTORY_LIMIT
                : Math.max(1, Math.min(requestedLimit, MAX_HISTORY_LIMIT));
        return repository.findHistory(limit);
    }

    public TrafficSummaryResponse getSummary(Integer requestedHours) {
        int hours = requestedHours == null ? 24
                : Math.max(1, Math.min(requestedHours, MAX_SUMMARY_HOURS));
        LocalDateTime cutoffUtc = LocalDateTime.now(ZoneOffset.UTC).minusHours(hours);
        return repository.summarizeLocalSince(cutoffUtc, hours);
    }
}
