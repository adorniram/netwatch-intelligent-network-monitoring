package ci.netwatch.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** Propriétés locales du frontend autorisé à appeler l'API. */
@ConfigurationProperties(prefix = "netwatch.cors")
public class CorsProperties {

    private String allowedOrigin = "http://127.0.0.1:5500";

    public String getAllowedOrigin() {
        return allowedOrigin;
    }

    public void setAllowedOrigin(String allowedOrigin) {
        this.allowedOrigin = allowedOrigin;
    }
}
