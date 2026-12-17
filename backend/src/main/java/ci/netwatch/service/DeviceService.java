package ci.netwatch.service;

import ci.netwatch.model.DeviceResponse;
import ci.netwatch.repository.DeviceRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Règles de lecture du parc d'appareils enregistré. */
@Service
public class DeviceService {

    private final DeviceRepository repository;

    public DeviceService(DeviceRepository repository) {
        this.repository = repository;
    }

    public List<DeviceResponse> getAll() {
        return repository.findAllLive();
    }

    public DeviceResponse getById(long id) {
        return repository.findLiveById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Appareil introuvable."));
    }
}
