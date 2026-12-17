package ci.netwatch.controller;

import ci.netwatch.model.DeviceResponse;
import ci.netwatch.service.DeviceService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoints de lecture des appareils enregistrés. */
@RestController
@RequestMapping("/api/devices")
public class DeviceController {

    private final DeviceService service;

    public DeviceController(DeviceService service) {
        this.service = service;
    }

    @GetMapping
    public List<DeviceResponse> getAll() {
        return service.getAll();
    }

    @GetMapping("/{id}")
    public DeviceResponse getById(@PathVariable("id") long id) {
        return service.getById(id);
    }
}
