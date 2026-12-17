package ci.netwatch.controller;

import ci.netwatch.model.HealthResponse;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Endpoint de diagnostic : le serveur peut répondre même si MySQL est arrêté. */
@RestController
@RequestMapping("/api")
public class HealthController {

    private static final Logger LOGGER = LoggerFactory.getLogger(HealthController.class);

    private final JdbcTemplate jdbc;

    public HealthController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/health")
    public HealthResponse getHealth() {
        String database;
        try {
            jdbc.queryForObject("SELECT 1", Integer.class);
            database = "UP";
        } catch (DataAccessException e) {
            LOGGER.warn("Le contrôle de santé ne peut pas joindre MySQL", e);
            database = "DOWN";
        }
        String status = "UP".equals(database) ? "UP" : "DEGRADED";
        return new HealthResponse(status, "UP", database, Instant.now());
    }
}
