package ci.netwatch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Démarre le serveur local NETWATCH et configure automatiquement Spring. */
@SpringBootApplication
@EnableScheduling
public class NetwatchApplication {

    public static void main(String[] args) {
        SpringApplication.run(NetwatchApplication.class, args);
    }
}
