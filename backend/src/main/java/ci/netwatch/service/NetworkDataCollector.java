package ci.netwatch.service;

import ci.netwatch.scanner.Device;
import ci.netwatch.scanner.LocalNetworkDetector;
import ci.netwatch.scanner.NmapScanner;
import ci.netwatch.scanner.NetworkCounters;
import ci.netwatch.scanner.NetworkInfo;
import ci.netwatch.scanner.WindowsNetworkCounterReader;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Collecte les appareils avec Nmap et le débit local avec les compteurs Windows. */
@Service
public class NetworkDataCollector {

    private static final Logger LOGGER = LoggerFactory.getLogger(NetworkDataCollector.class);
    private final JdbcTemplate jdbc;
    private final LocalNetworkDetector detector = new LocalNetworkDetector();
    private final NmapScanner scanner = new NmapScanner();
    private final WindowsNetworkCounterReader counterReader = new WindowsNetworkCounterReader();
    private final Clock clock = Clock.systemUTC();

    private NetworkCounters previousCounters;
    private long previousCounterTimeNanos;

    public NetworkDataCollector(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Enregistre un échantillon par seconde ; ces valeurs concernent uniquement ce PC. */
    @Scheduled(fixedDelay = 1_000, initialDelay = 5_000)
    public void collectTraffic() {
        try {
            NetworkInfo network = detector.detect();
            NetworkCounters current = counterReader.read(network.interfaceIndex());
            long currentTime = System.nanoTime();
            if (previousCounters != null) {
                long elapsedMs = Math.max(1, (currentTime - previousCounterTimeNanos) / 1_000_000);
                long received = nonNegativeDelta(current.receivedBytes(), previousCounters.receivedBytes());
                long sent = nonNegativeDelta(current.sentBytes(), previousCounters.sentBytes());
                LocalDateTime measuredAt = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
                jdbc.update("INSERT INTO traffic_measurements "
                                + "(scope, device_id, received_bytes, sent_bytes, interval_ms, "
                                + "measured_at, measurement_source, record_origin) "
                                + "VALUES ('LOCAL_PC', NULL, ?, ?, ?, ?, 'WINDOWS_COUNTER', 'LIVE')",
                        received, sent, (int) Math.min(elapsedMs, Integer.MAX_VALUE), measuredAt);
            }
            previousCounters = current;
            previousCounterTimeNanos = currentTime;
        } catch (Exception e) {
            LOGGER.warn("Mesure de débit local ignorée : {}", e.getMessage());
        }
    }

    /** Découvre les hôtes toutes les minutes ; une panne de scan ne les marque pas hors ligne. */
    @Scheduled(fixedDelay = 60_000, initialDelay = 10_000)
    @Transactional
    public void collectDevices() {
        try {
            NetworkInfo network = detector.detect();
            List<Device> found = scanner.scan(network.cidr());
            persistScan(found, network);
            LOGGER.info("Découverte réseau terminée : {} hôte(s) détecté(s).", found.size());
        } catch (Exception e) {
            LOGGER.warn("Découverte Nmap ignorée ; l'état en base est conservé : {}", e.getMessage());
        }
    }

    public void persistScan(List<Device> found, NetworkInfo network) {
        LocalDateTime nowUtc = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
        Map<String, ExistingDevice> existingByIp = new HashMap<>();
        jdbc.query("SELECT id, ip_address, is_online FROM devices WHERE record_origin = 'LIVE'",
                (RowCallbackHandler) rs -> existingByIp.putIfAbsent(rs.getString("ip_address"),
                        new ExistingDevice(rs.getLong("id"), rs.getBoolean("is_online"))));

        Set<String> foundIps = new HashSet<>();
        for (Device device : found) {
            foundIps.add(device.ip());
            ExistingDevice existing = existingByIp.get(device.ip());
            long deviceId;
            boolean shouldAlert = existing == null || !existing.online();
            String hostname = blankToNull(device.hostname());
            String vendor = blankToNull(device.vendor());
            String mac = "—".equals(device.mac()) ? null : blankToNull(device.mac());
            if (device.ip().equals(network.localIp())) {
                mac = blankToNull(network.localMac());
            }

            if (existing == null) {
                jdbc.update("INSERT INTO devices (ip_address, mac_address, hostname, vendor_estimated, "
                                + "device_type_estimated, is_online, first_seen, last_seen, record_origin) "
                                + "VALUES (?, ?, ?, ?, 'UNKNOWN', TRUE, ?, ?, 'LIVE')",
                        device.ip(), mac, hostname, vendor, nowUtc, nowUtc);
                deviceId = jdbc.queryForObject("SELECT LAST_INSERT_ID()", Long.class);
                existingByIp.put(device.ip(), new ExistingDevice(deviceId, true));
            } else {
                deviceId = existing.id();
                jdbc.update("UPDATE devices SET mac_address=?, hostname=?, vendor_estimated=?, "
                                + "is_online=TRUE, last_seen=? WHERE id=?",
                        mac, hostname, vendor, nowUtc, deviceId);
                existingByIp.put(device.ip(), new ExistingDevice(deviceId, true));
            }

            if (shouldAlert) {
                jdbc.update("INSERT INTO connections (device_id, detected_by, connected_at, record_origin) "
                        + "VALUES (?, 'NMAP', ?, 'LIVE')", deviceId, nowUtc);
                addAlert("DEVICE_APPEARED", "INFO", deviceId,
                        "Appareil détecté sur le réseau : " + device.ip(), nowUtc);
            }
        }

        for (Map.Entry<String, ExistingDevice> entry : existingByIp.entrySet()) {
            ExistingDevice device = entry.getValue();
            if (device.online() && !foundIps.contains(entry.getKey())) {
                jdbc.update("UPDATE devices SET is_online=FALSE WHERE id=?", device.id());
                jdbc.update("UPDATE connections SET disconnected_at=? "
                                + "WHERE device_id=? AND disconnected_at IS NULL",
                        nowUtc, device.id());
                addAlert("DEVICE_DISAPPEARED", "WARNING", device.id(),
                        "Appareil non détecté lors du dernier scan : " + entry.getKey(), nowUtc);
            }
        }
    }

    private void addAlert(String type, String severity, long deviceId,
                          String message, LocalDateTime occurredAt) {
        jdbc.update("INSERT INTO alerts (alert_type, severity, device_id, message, occurred_at, record_origin) "
                        + "VALUES (?, ?, ?, ?, ?, 'LIVE')",
                type, severity, deviceId, message, occurredAt);
    }

    private static long nonNegativeDelta(long current, long previous) {
        return current >= previous ? current - previous : 0;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private record ExistingDevice(long id, boolean online) { }
}
