package ci.netwatch.controller;

import ci.netwatch.model.TrafficLiveResponse;
import ci.netwatch.model.TrafficResponse;
import ci.netwatch.model.TrafficSummaryResponse;
import ci.netwatch.service.TrafficService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de débit local et d'historique. */
@RestController
@RequestMapping("/api/traffic")
public class TrafficController {

    private final TrafficService service;

    public TrafficController(TrafficService service) {
        this.service = service;
    }

    @GetMapping("/live")
    public TrafficLiveResponse getLive() {
        return service.getLive();
    }

    @GetMapping("/history")
    public List<TrafficResponse> getHistory(
            @RequestParam(name = "limit", required = false) Integer limit) {
        return service.getHistory(limit);
    }

    @GetMapping("/summary")
    public TrafficSummaryResponse getSummary(
            @RequestParam(name = "hours", required = false) Integer hours) {
        return service.getSummary(hours);
    }
}
