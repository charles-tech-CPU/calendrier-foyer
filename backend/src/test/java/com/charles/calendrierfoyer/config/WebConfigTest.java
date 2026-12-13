package com.charles.calendrierfoyer.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;

class WebConfigTest {

    private static final String[] DEFAULTS = {"http://*:5177", "https://*.ts.net:[*]", "http://*:5178", "http://*:8185"
    };

    /** Expose la configuration CORS enregistree (methode protegee de CorsRegistry). */
    private static final class InspectableCorsRegistry extends CorsRegistry {
        Map<String, CorsConfiguration> configurations() {
            return getCorsConfigurations();
        }
    }

    private static CorsConfiguration apiCors(String allowedOrigins) {
        InspectableCorsRegistry registry = new InspectableCorsRegistry();
        new WebConfig(allowedOrigins).addCorsMappings(registry);
        return registry.configurations().get("/api/**");
    }

    @Test
    void chaqueMotifDUneListeEstAutorise() {
        CorsConfiguration api = apiCors("http://*:8180, https://*:8280");

        assertThat(api.getAllowedOriginPatterns()).containsExactly("http://*:8180", "https://*:8280");
        for (String origin : new String[] {
            "http://192.168.1.20:8180",
            "http://localhost:8180",
            "https://serveur-foyer.tail0af124.ts.net:8280",
            "https://localhost:8280"
        }) {
            assertThat(api.checkOrigin(origin)).as(origin).isEqualTo(origin);
        }
    }

    @Test
    void uneOrigineHorsDeLaListeEstRefusee() {
        CorsConfiguration api = apiCors("http://*:8180,https://*:8280");

        // bon port mais mauvais protocole, et motifs par defaut remplaces par la liste
        assertThat(api.checkOrigin("https://192.168.1.20:8180")).isNull();
        assertThat(api.checkOrigin("http://serveur-foyer.tail0af124.ts.net:8280"))
                .isNull();
        assertThat(api.checkOrigin("http://localhost:5177")).isNull();
    }

    @Test
    void sansVariableLeFrontendViteEtTailscaleSontAutorises() {
        CorsConfiguration api = apiCors("");

        assertThat(api.getAllowedOriginPatterns()).containsExactly(DEFAULTS);
        assertThat(api.checkOrigin("http://localhost:5177")).isEqualTo("http://localhost:5177");
        assertThat(api.checkOrigin("http://192.168.1.20:5177")).isEqualTo("http://192.168.1.20:5177");
        assertThat(api.checkOrigin("https://serveur-foyer.tail0af124.ts.net:8443"))
                .isEqualTo("https://serveur-foyer.tail0af124.ts.net:8443");
        assertThat(api.checkOrigin("http://autre-site.example")).isNull();
        assertThat(api.checkOrigin("http://192.168.1.20:8080")).isNull();
        assertThat(api.getAllowedMethods()).contains("GET", "POST", "PUT", "PATCH", "DELETE");
    }

    @Test
    void sansVariableLePortailFoyerEstAutorise() {
        CorsConfiguration api = apiCors(null);

        // portail-foyer : dev Vite (5178) et HTTP en LAN (8185)
        assertThat(api.checkOrigin("http://localhost:5178")).isEqualTo("http://localhost:5178");
        assertThat(api.checkOrigin("http://192.168.1.20:8185")).isEqualTo("http://192.168.1.20:8185");
        assertThat(api.checkOrigin("https://serveur-foyer.tail0af124.ts.net:8285"))
                .isEqualTo("https://serveur-foyer.tail0af124.ts.net:8285");
    }

    @Test
    void decoupageDeLaListe() {
        assertThat(WebConfig.parseOrigins("http://*:8180")).containsExactly("http://*:8180");
        assertThat(WebConfig.parseOrigins(" http://*:8180 , ,https://*:8280, "))
                .containsExactly("http://*:8180", "https://*:8280");
        assertThat(WebConfig.parseOrigins(null)).containsExactly(DEFAULTS);
        assertThat(WebConfig.parseOrigins(" , ")).containsExactly(DEFAULTS);
    }
}
