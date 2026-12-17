package ci.netwatch.service;

import ci.netwatch.scanner.LocalNetworkDetector;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Informations de la carte réseau active, détectées localement. */
@Service
public class NetworkService {

    private final LocalNetworkDetector detector = new LocalNetworkDetector();

    public Map<String, Object> getStatus() throws IOException {
        var network = detector.detect();
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("status", "CONNECTED");
        status.put("interfaceName", network.interfaceName());
        status.put("localIp", network.localIp());
        status.put("gatewayIp", network.gatewayIp());
        status.put("cidr", network.cidr());
        status.put("publicIp", null);
        status.put("measurementScope", "PC_LOCAL_ONLY");
        return status;
    }
}
