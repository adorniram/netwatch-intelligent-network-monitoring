package ci.netwatch.controller;

import ci.netwatch.model.ConnectionResponse;
import ci.netwatch.service.ConnectionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** API de lecture de l'historique des connexions. */
@RestController
@RequestMapping("/api/connections")
public class ConnectionController {

    private final ConnectionService service;

    public ConnectionController(ConnectionService service) {
        this.service = service;
    }

    @GetMapping
    public List<ConnectionResponse> getLatest(
            @RequestParam(name = "limit", required = false) Integer limit) {
        return service.getLatest(limit);
    }
}
