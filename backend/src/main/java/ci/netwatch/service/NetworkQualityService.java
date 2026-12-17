package ci.netwatch.service;

import ci.netwatch.config.NetworkQualityProperties;
import ci.netwatch.model.IcmpTargetMeasurement;
import ci.netwatch.model.NetworkQualityResponse;
import ci.netwatch.scanner.LocalNetworkDetector;
import ci.netwatch.scanner.NetworkInfo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/** Mesure réellement la qualité ICMP depuis ce PC, sans analyser le contenu du trafic. */
@Service
public class NetworkQualityService {

    private static final Logger LOGGER = LoggerFactory.getLogger(NetworkQualityService.class);
    private static final Pattern WINDOWS_PING_TIME = Pattern.compile(
            "(?:time|temps)\\s*([=<])\\s*(\\d+)\\s*ms", Pattern.CASE_INSENSITIVE);
    private static final String LIMITATION = "ICMP peut être filtré par le routeur ou le fournisseur. "
            + "Aucune réponse ne prouve donc pas, à elle seule, une coupure Internet.";

    private final NetworkQualityProperties properties;
    private final LocalNetworkDetector detector = new LocalNetworkDetector();
    private final AtomicReference<NetworkQualityResponse> latest = new AtomicReference<>();

    public NetworkQualityService(NetworkQualityProperties properties) {
        this.properties = properties;
    }

    /** Lance un nouveau relevé selon l'intervalle défini dans application.properties. */
    @Scheduled(fixedDelayString = "${netwatch.quality.interval-ms:60000}", initialDelay = 2_000)
    public void collectQuality() {
        int count = clamp(properties.getProbeCount(), 1, 10);
        int timeout = clamp(properties.getTimeoutMs(), 500, 5_000);
        int intervalSeconds = Math.max(1, properties.getIntervalMs() / 1_000);

        IcmpTargetMeasurement gateway;
        try {
            NetworkInfo network = detector.detect();
            gateway = measure("Passerelle", network.gatewayIp(), count, timeout);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Impossible de déterminer la passerelle pour la mesure ICMP : {}", e.getMessage());
            gateway = unavailable("Passerelle", null);
        }

        IcmpTargetMeasurement internet = measure("Internet", properties.getInternetTarget(), count, timeout);
        NetworkQualityResponse result = new NetworkQualityResponse(gateway, internet, "ICMPv4",
                count, intervalSeconds, timeout, Instant.now(), LIMITATION);
        latest.set(result);
        LOGGER.info("Sondes ICMP : passerelle {} ({}), cible Internet {} ({})",
                gateway.targetAddress(), gateway.state(), internet.targetAddress(), internet.state());
    }

    /** Renvoie la dernière mesure ; les champs restent absents avant le premier cycle. */
    public NetworkQualityResponse getLatest() {
        NetworkQualityResponse result = latest.get();
        if (result != null) return result;
        int count = clamp(properties.getProbeCount(), 1, 10);
        int timeout = clamp(properties.getTimeoutMs(), 500, 5_000);
        return new NetworkQualityResponse(unavailable("Passerelle", null),
                unavailable("Internet", properties.getInternetTarget()), "ICMPv4", count,
                Math.max(1, properties.getIntervalMs() / 1_000), timeout, null, LIMITATION);
    }

    private IcmpTargetMeasurement measure(String label, String address, int count, int timeoutMs) {
        if (!isIpv4(address)) return unavailable(label, address);

        int received = 0;
        List<Double> latencies = new ArrayList<>();
        for (int probe = 0; probe < count; probe++) {
            ProbeResult result = pingOnce(address, timeoutMs);
            if (!result.commandStarted()) return unavailable(label, address);
            if (result.latencyMs() != null) {
                received++;
                latencies.add(result.latencyMs());
            }
        }

        double loss = 100.0 * (count - received) / count;
        if (latencies.isEmpty()) {
            return new IcmpTargetMeasurement(label, address, "NO_RESPONSE", count, 0, loss,
                    null, null, null);
        }
        double average = latencies.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
        double minimum = latencies.stream().mapToDouble(Double::doubleValue).min().orElseThrow();
        double maximum = latencies.stream().mapToDouble(Double::doubleValue).max().orElseThrow();
        return new IcmpTargetMeasurement(label, address, "MEASURED", count, received, loss,
                average, minimum, maximum);
    }

    /** Exécute ping.exe avec une adresse numérique, jamais une commande construite par le shell. */
    private ProbeResult pingOnce(String address, int timeoutMs) {
        Process process = null;
        try {
            process = new ProcessBuilder("ping.exe", "-4", "-n", "1", "-w",
                    Integer.toString(timeoutMs), address).redirectErrorStream(true).start();
            if (!process.waitFor(timeoutMs + 2_000L, TimeUnit.MILLISECONDS)) {
                process.destroyForcibly();
                return new ProbeResult(true, null);
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            Matcher matcher = WINDOWS_PING_TIME.matcher(output);
            if (!matcher.find()) return new ProbeResult(true, null);
            double milliseconds = Double.parseDouble(matcher.group(2));
            double latency = "<".equals(matcher.group(1)) ? Math.max(0.1, milliseconds / 2.0) : milliseconds;
            return new ProbeResult(true, latency);
        } catch (IOException e) {
            LOGGER.warn("La sonde ICMP vers {} n'a pas pu démarrer : {}", address, e.getMessage());
            return new ProbeResult(false, null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            if (process != null) process.destroyForcibly();
            return new ProbeResult(true, null);
        } catch (RuntimeException e) {
            LOGGER.warn("Échec de la lecture de la sonde ICMP vers {} : {}", address, e.getMessage());
            return new ProbeResult(true, null);
        }
    }

    private static IcmpTargetMeasurement unavailable(String label, String address) {
        return new IcmpTargetMeasurement(label, address, "UNAVAILABLE", 0, 0,
                null, null, null, null);
    }

    private static boolean isIpv4(String address) {
        if (address == null) return false;
        String[] octets = address.split("\\.", -1);
        if (octets.length != 4) return false;
        for (String octet : octets) {
            if (!octet.matches("\\d{1,3}")) return false;
            try {
                if (Integer.parseInt(octet) > 255) return false;
            } catch (NumberFormatException e) {
                return false;
            }
        }
        return true;
    }

    private static int clamp(int value, int minimum, int maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    private record ProbeResult(boolean commandStarted, Double latencyMs) { }
}
