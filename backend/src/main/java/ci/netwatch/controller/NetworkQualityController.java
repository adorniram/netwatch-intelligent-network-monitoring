package ci.netwatch.controller;

import ci.netwatch.model.NetworkQualityResponse;
import ci.netwatch.service.NetworkQualityService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Expose les dernières mesures ICMP sans dépendre de MySQL. */
@RestController
@RequestMapping("/api/network/quality")
public class NetworkQualityController {

    private final NetworkQualityService service;

    public NetworkQualityController(NetworkQualityService service) {
        this.service = service;
    }

    @GetMapping
    public NetworkQualityResponse getQuality() {
        return service.getLatest();
    }
}
