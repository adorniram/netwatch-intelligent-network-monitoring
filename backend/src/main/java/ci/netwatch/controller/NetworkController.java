package ci.netwatch.controller;

import ci.netwatch.service.NetworkService;
import java.io.IOException;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint du statut de l'interface réseau locale. */
@RestController
@RequestMapping("/api/network")
public class NetworkController {

    private final NetworkService service;

    public NetworkController(NetworkService service) {
        this.service = service;
    }

    @GetMapping("/status")
    public Map<String, Object> getStatus() throws IOException {
        return service.getStatus();
    }
}
