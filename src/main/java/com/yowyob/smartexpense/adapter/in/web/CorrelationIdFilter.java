package com.yowyob.smartexpense.adapter.in.web;

import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;
import reactor.util.context.ContextView;

/**
 * Reprend le {@code X-Correlation-Id} posé par le BFF, pour suivre une requête d'un bout à
 * l'autre (P2).
 *
 * <p>Sans en-tête, ou avec une valeur qui n'a pas la forme attendue (100 caractères au plus,
 * lettres, chiffres et {@code . _ : -}), un identifiant est créé. Il est renvoyé dans la réponse,
 * y compris sur un refus de la sécurité, puisque ce filtre passe en premier. Il est aussi gardé
 * pour la suite de la requête : le journal l'enregistre, les appels au Kernel le transmettent et
 * les erreurs inattendues le citent dans les journaux du serveur.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter implements WebFilter {

  public static final String ENTETE = "X-Correlation-Id";

  /** Clé de l'identifiant, dans les attributs de l'échange et dans le contexte Reactor. */
  public static final String CLE = CorrelationIdFilter.class.getName();

  private static final Pattern FORME = Pattern.compile("[A-Za-z0-9._:-]{1,100}");

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    String recu = exchange.getRequest().getHeaders().getFirst(ENTETE);
    String identifiant = recu != null && FORME.matcher(recu).matches()
        ? recu
        : UUID.randomUUID().toString();
    exchange.getAttributes().put(CLE, identifiant);
    exchange.getResponse().getHeaders().set(ENTETE, identifiant);
    return chain.filter(exchange).contextWrite(Context.of(CLE, identifiant));
  }

  /** L'identifiant de la requête en cours, lu dans le contexte Reactor. */
  public static Optional<String> depuis(ContextView contexte) {
    return contexte.getOrEmpty(CLE);
  }

  /** L'identifiant de la requête, lu dans l'échange, ou {@code null} hors requête. */
  public static String depuis(ServerWebExchange exchange) {
    return exchange.getAttribute(CLE);
  }
}
