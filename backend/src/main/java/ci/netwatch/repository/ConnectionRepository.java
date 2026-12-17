package ci.netwatch.repository;

import ci.netwatch.model.ConnectionResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Lecture de l'historique des connexions réelles. */
@Repository
public class ConnectionRepository {

    private final JdbcTemplate jdbc;

    public ConnectionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<ConnectionResponse> findLatestLive(int limit) {
        return jdbc.query("SELECT c.id, c.device_id, d.ip_address, d.hostname, c.detected_by, "
                        + "c.connected_at, c.disconnected_at FROM connections c "
                        + "JOIN devices d ON d.id = c.device_id "
                        + "WHERE c.record_origin = 'LIVE' AND d.record_origin = 'LIVE' "
                        + "ORDER BY c.connected_at DESC LIMIT ?",
                (rs, row) -> mapConnection(rs), limit);
    }

    private static ConnectionResponse mapConnection(ResultSet rs) throws SQLException {
        var disconnected = rs.getTimestamp("disconnected_at");
        return new ConnectionResponse(rs.getLong("id"), rs.getLong("device_id"),
                rs.getString("ip_address"), rs.getString("hostname"),
                rs.getString("detected_by"), rs.getTimestamp("connected_at").toLocalDateTime(),
                disconnected == null ? null : disconnected.toLocalDateTime());
    }
}
