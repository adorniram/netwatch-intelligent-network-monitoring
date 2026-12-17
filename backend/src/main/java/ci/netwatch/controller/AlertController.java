package ci.netwatch.controller;

import ci.netwatch.model.AlertResponse;
import ci.netwatch.service.AlertService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint de lecture des cent alertes réelles les plus récentes. */
@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping
    public List<AlertResponse> getLatest() {
        return service.getLatest();
    }
}
