package ci.netwatch.service;

import ci.netwatch.model.AlertResponse;
import ci.netwatch.repository.AlertRepository;
import java.util.List;
import org.springframework.stereotype.Service;

/** Fournit les alertes réelles les plus récentes. */
@Service
public class AlertService {

    private final AlertRepository repository;

    public AlertService(AlertRepository repository) {
        this.repository = repository;
    }

    public List<AlertResponse> getLatest() {
        return repository.findLatestLive();
    }
}
