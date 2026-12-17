package ci.netwatch.repository;

import ci.netwatch.model.DeviceResponse;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Accès SQL à la table devices. */
@Repository
public class DeviceRepository {

    private static final String COLUMNS = "id, ip_address, mac_address, hostname, "
            + "vendor_estimated, device_type_estimated, is_online, first_seen, last_seen";
    private final JdbcTemplate jdbc;

    public DeviceRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<DeviceResponse> findAllLive() {
        return jdbc.query("SELECT " + COLUMNS + " FROM devices "
                        + "WHERE record_origin = 'LIVE' ORDER BY is_online DESC, last_seen DESC",
                (rs, row) -> mapDevice(rs));
    }

    public Optional<DeviceResponse> findLiveById(long id) {
        return jdbc.query("SELECT " + COLUMNS + " FROM devices "
                        + "WHERE id = ? AND record_origin = 'LIVE'",
                (rs, row) -> mapDevice(rs), id).stream().findFirst();
    }

    private static DeviceResponse mapDevice(ResultSet rs) throws SQLException {
        return new DeviceResponse(
                rs.getLong("id"), rs.getString("ip_address"), rs.getString("mac_address"),
                rs.getString("hostname"), rs.getString("vendor_estimated"),
                rs.getString("device_type_estimated"), rs.getBoolean("is_online"),
                rs.getTimestamp("first_seen").toLocalDateTime(),
                rs.getTimestamp("last_seen").toLocalDateTime());
    }
}
