package ci.netwatch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Paramètres des sondes ICMP exécutées par le PC local. */
@Component
@ConfigurationProperties(prefix = "netwatch.quality")
public class NetworkQualityProperties {

    private String internetTarget = "1.1.1.1";
    private int probeCount = 4;
    private int intervalMs = 60_000;
    private int timeoutMs = 1_200;

    public String getInternetTarget() { return internetTarget; }
    public void setInternetTarget(String internetTarget) { this.internetTarget = internetTarget; }
    public int getProbeCount() { return probeCount; }
    public void setProbeCount(int probeCount) { this.probeCount = probeCount; }
    public int getIntervalMs() { return intervalMs; }
    public void setIntervalMs(int intervalMs) { this.intervalMs = intervalMs; }
    public int getTimeoutMs() { return timeoutMs; }
    public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
}
