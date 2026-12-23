package com.yowyob.smartexpense.adapter.in.web;

import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Reprend le {@code X-Correlation-Id} posé par le BFF, pour suivre une requête d'un bout à
 * l'autre dans les journaux (P2).
 *
 * <p>Squelette : laisse passer la requête et n'est pas encore enregistré. À faire : lire
 * l'en-tête ou en créer un, le renvoyer dans la réponse et le placer dans le contexte des
 * journaux, puis annoter la classe {@code @Component}.
 */
public class CorrelationIdFilter implements WebFilter {

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    return chain.filter(exchange);
  }
}
