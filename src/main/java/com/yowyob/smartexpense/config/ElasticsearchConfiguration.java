package com.yowyob.smartexpense.config;

import java.util.List;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchConnectionDetails;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchConnectionDetails.Node;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchConnectionDetails.Node.Protocol;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.ReactiveHealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.AnnotatedTypeMetadata;
import reactor.core.publisher.Mono;

/**
 * Elasticsearch est « external » (.yowyob/infrastructure.yaml) : tant que le DevOps ne l'a pas rendu
 * accessible, le .env fournit {@code ELASTICSEARCH_URI=} vide. Spring Boot lit alors une liste d'adresses
 * vide, le client Elasticsearch refuse de se créer (« hosts must not be null nor empty ») et le backend
 * ne démarre pas.
 *
 * <p>Cette configuration ne s'applique que dans ce cas. Le client vise l'adresse par défaut
 * (http://localhost:9200), où rien ne répond en production : le backend démarre, seules les opérations
 * de recherche échouent. Le contrôle de santé « elasticsearch » répond UNKNOWN au lieu de DOWN, pour
 * qu'un service pas encore fourni ne fasse pas passer {@code /actuator/health} à DOWN.
 *
 * <p>Dès que {@code ELASTICSEARCH_URI} est renseignée, cette classe est ignorée : Spring Boot configure
 * le client et son contrôle de santé à partir de {@code spring.elasticsearch.*} (application.yml).
 */
@Configuration(proxyBeanMethods = false)
@Conditional(ElasticsearchConfiguration.UriVide.class)
public class ElasticsearchConfiguration {

    @Bean
    ElasticsearchConnectionDetails elasticsearchConnectionDetails() {
        return () -> List.of(new Node("localhost", 9200, Protocol.HTTP));
    }

    /** Ce nom de bean remplace l'indicateur de santé Elasticsearch que Spring Boot aurait créé. */
    @Bean
    ReactiveHealthIndicator elasticsearchHealthIndicator() {
        return () -> Mono.just(Health.unknown()
                .withDetail("raison", "ELASTICSEARCH_URI n'est pas renseignée")
                .build());
    }

    /** Vraie quand spring.elasticsearch.uris est définie mais vide, comme avec ELASTICSEARCH_URI= dans le .env. */
    static class UriVide implements Condition {
        @Override
        public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
            String uris = context.getEnvironment().getProperty("spring.elasticsearch.uris");
            return uris != null && uris.isBlank();
        }
    }
}
