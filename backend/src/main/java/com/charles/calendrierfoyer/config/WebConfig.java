package com.charles.calendrierfoyer.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

/**
 * Origines autorisees a appeler l'API, lues dans la variable d'environnement
 * CORS_ALLOWED_ORIGINS : une liste de motifs separes par des virgules, espaces
 * toleres (ex: "http://*:8180,https://*:8280"). Un motif accepte "*" dans l'hote et
 * "[*]" pour le port (ex: "https://*.ts.net:[*]").
 *
 * Variable absente, vide ou sans motif exploitable : DEFAULT_ALLOWED_ORIGINS, soit le
 * serveur de dev Vite (port 5177) quel que soit l'hote (le front appelle l'API via
 * window.location.hostname), les pages servies en HTTPS via Tailscale, et le
 * portail-foyer (widget "prochain evenement") en dev Vite (5178) et en HTTP LAN (8185).
 *
 * Les motifs passent par allowedOriginPatterns (et non allowedOrigins, qui refuse les
 * jokers). Le CORS est applique par un filtre servlet plutot que par Spring MVC : les
 * reponses d'erreur produites avant le controleur (ex: 413 d'une photo trop lourde,
 * levee pendant le decodage multipart) portent ainsi aussi les en-tetes CORS, sans quoi
 * le navigateur masquerait le message au frontend ("Network Error").
 */
@Configuration
public class WebConfig {

    static final String DEFAULT_ALLOWED_ORIGINS = "http://*:5177,https://*.ts.net:[*],http://*:5178,http://*:8185";

    private final String[] allowedOrigins;

    public WebConfig(@Value("${app.cors.allowed-origins:}") String allowedOrigins) {
        this.allowedOrigins = parseOrigins(allowedOrigins);
    }

    /** Motifs de la liste, sans espaces ni entrees vides ; les motifs par defaut si la liste n'en contient aucun. */
    static String[] parseOrigins(String list) {
        String[] patterns = split(list);
        return patterns.length > 0 ? patterns : split(DEFAULT_ALLOWED_ORIGINS);
    }

    private static String[] split(String list) {
        if (list == null) {
            return new String[0];
        }
        return Arrays.stream(list.split(","))
                .map(String::trim)
                .filter(pattern -> !pattern.isEmpty())
                .toArray(String[]::new);
    }

    UrlBasedCorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration api = new CorsConfiguration();
        api.setAllowedOriginPatterns(Arrays.asList(allowedOrigins));
        api.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        api.addAllowedHeader(CorsConfiguration.ALL);
        api.setMaxAge(1800L); // comme la configuration par defaut de Spring MVC
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", api);
        return source;
    }

    @Bean
    public FilterRegistrationBean<CorsFilter> corsFilter() {
        FilterRegistrationBean<CorsFilter> registration =
                new FilterRegistrationBean<>(new CorsFilter(corsConfigurationSource()));
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }
}
