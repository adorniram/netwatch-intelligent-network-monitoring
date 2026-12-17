package ci.netwatch.repository;

import ci.netwatch.model.AlertResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Accès SQL aux alertes les plus récentes. */
@Repository
public class AlertRepository {

    private final JdbcTemplate jdbc;

    public AlertRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<AlertResponse> findLatestLive() {
        return jdbc.query("SELECT id, alert_type, severity, device_id, message, occurred_at, "
                        + "acknowledged_at FROM alerts WHERE record_origin = 'LIVE' "
                        + "ORDER BY occurred_at DESC LIMIT 100",
                (rs, row) -> mapAlert(rs));
    }

    private static AlertResponse mapAlert(ResultSet rs) throws SQLException {
        long rawDeviceId = rs.getLong("device_id");
        Long deviceId = rs.wasNull() ? null : rawDeviceId;
        var acknowledged = rs.getTimestamp("acknowledged_at");
        return new AlertResponse(rs.getLong("id"), rs.getString("alert_type"),
                rs.getString("severity"), deviceId, rs.getString("message"),
                rs.getTimestamp("occurred_at").toLocalDateTime(),
                acknowledged == null ? null : acknowledged.toLocalDateTime());
    }
}
