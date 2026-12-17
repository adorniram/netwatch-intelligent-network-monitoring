package ci.netwatch.service;

import ci.netwatch.model.ConnectionResponse;
import ci.netwatch.repository.ConnectionRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** Règles de consultation de l'historique des connexions. */
@Service
public class ConnectionService {

    private static final int DEFAULT_LIMIT = 100;
    private static final int MAX_LIMIT = 1_000;
    private final ConnectionRepository repository;

    public ConnectionService(ConnectionRepository repository) {
        this.repository = repository;
    }

    public List<ConnectionResponse> getLatest(Integer requestedLimit) {
        int limit = requestedLimit == null ? DEFAULT_LIMIT
                : Math.max(1, Math.min(requestedLimit, MAX_LIMIT));
        return repository.findLatestLive(limit);
    }
}
