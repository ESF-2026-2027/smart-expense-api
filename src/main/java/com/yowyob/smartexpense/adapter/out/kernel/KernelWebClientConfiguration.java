package com.yowyob.smartexpense.adapter.out.kernel;

import com.yowyob.smartexpense.adapter.in.web.CorrelationIdFilter;
import com.yowyob.smartexpense.config.KernelClientProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.server.resource.web.reactive.function.client.ServerBearerExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/**
 * Le client HTTP du Kernel, partagé par {@link AppelKernel} et les clients générés.
 *
 * <ul>
 *   <li>En-têtes fixes : l'application ({@code X-Client-Id}, {@code X-Api-Key}) et un tenant par
 *       défaut, que chaque appel typé remplace par celui du {@code ContexteUtilisateur}.
 *   <li>Le jeton de l'utilisateur de la requête en cours est relayé : le Kernel refuse la clé
 *       seule (403), et il n'accorde pas de jeton propre au backend.
 *   <li>Le {@code X-Correlation-Id} de la requête en cours est transmis.
 * </ul>
 */
@Configuration
public class KernelWebClientConfiguration {

  @Bean
  WebClient kernelWebClient(KernelClientProperties properties) {
    return configurer(WebClient.builder(), properties).build();
  }

  /** Réglages du client, appliqués aussi par les tests à un client d'essai. */
  static WebClient.Builder configurer(WebClient.Builder builder, KernelClientProperties properties) {
    return builder
        .baseUrl(properties.baseUrl())
        .defaultHeader("X-Client-Id", properties.clientId())
        .defaultHeader("X-Api-Key", properties.apiKey())
        .defaultHeader("X-Tenant-Id", properties.tenantId())
        .defaultHeader(HttpHeaders.ACCEPT, "application/json")
        .filter(new ServerBearerExchangeFilterFunction())
        .filter(transmettreLaCorrelation());
  }

  private static ExchangeFilterFunction transmettreLaCorrelation() {
    return ExchangeFilterFunction.ofRequestProcessor(requete -> Mono.deferContextual(contexte ->
        Mono.just(CorrelationIdFilter.depuis(contexte)
            .map(identifiant -> ClientRequest.from(requete)
                .headers(entetes -> entetes.set(CorrelationIdFilter.ENTETE, identifiant))
                .build())
            .orElse(requete))));
  }
}
