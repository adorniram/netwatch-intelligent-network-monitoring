package ci.netwatch.repository;

import ci.netwatch.model.TrafficResponse;
import ci.netwatch.model.TrafficSummaryResponse;
import java.time.LocalDateTime;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Accès SQL aux mesures ; limite contrôlée par TrafficService. */
@Repository
public class TrafficRepository {

    private static final String COLUMNS = "id, scope, device_id, received_bytes, sent_bytes, "
            + "interval_ms, measured_at, measurement_source";
    private final JdbcTemplate jdbc;

    public TrafficRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<TrafficResponse> findLatestLocal() {
        return jdbc.query("SELECT " + COLUMNS + " FROM traffic_measurements "
                        + "WHERE scope = 'LOCAL_PC' AND record_origin = 'LIVE' "
                        + "ORDER BY measured_at DESC LIMIT 1",
                (rs, row) -> mapTraffic(rs)).stream().findFirst();
    }

    public List<TrafficResponse> findHistory(int limit) {
        return jdbc.query("SELECT " + COLUMNS + " FROM traffic_measurements "
                        + "WHERE record_origin = 'LIVE' ORDER BY measured_at DESC LIMIT ?",
                (rs, row) -> mapTraffic(rs), limit);
    }

    public TrafficSummaryResponse summarizeLocalSince(LocalDateTime sinceUtc, int periodHours) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(received_bytes), 0) AS received_bytes, "
                        + "COALESCE(SUM(sent_bytes), 0) AS sent_bytes, COUNT(*) AS measurement_count "
                        + "FROM traffic_measurements WHERE scope = 'LOCAL_PC' "
                        + "AND record_origin = 'LIVE' AND measured_at >= ?",
                (rs, row) -> new TrafficSummaryResponse(periodHours,
                        rs.getLong("received_bytes"), rs.getLong("sent_bytes"),
                        rs.getLong("measurement_count")), sinceUtc);
    }

    private static TrafficResponse mapTraffic(ResultSet rs) throws SQLException {
        long received = rs.getLong("received_bytes");
        long sent = rs.getLong("sent_bytes");
        int intervalMs = rs.getInt("interval_ms");
        long rawDeviceId = rs.getLong("device_id");
        Long deviceId = rs.wasNull() ? null : rawDeviceId;
        double intervalSeconds = intervalMs / 1_000.0;
        double downloadMbps = received * 8.0 / intervalSeconds / 1_000_000.0;
        double uploadMbps = sent * 8.0 / intervalSeconds / 1_000_000.0;
        return new TrafficResponse(rs.getLong("id"), rs.getString("scope"), deviceId,
                received, sent, intervalMs, downloadMbps, uploadMbps,
                rs.getTimestamp("measured_at").toLocalDateTime(),
                rs.getString("measurement_source"));
    }
}
