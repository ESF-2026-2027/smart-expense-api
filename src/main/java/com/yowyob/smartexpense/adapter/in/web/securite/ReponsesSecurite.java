package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.adapter.in.web.ReponseErreur;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationFailureHandler;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Les refus de Spring Security, dans la forme d'erreur commune de l'API ({@link ReponseErreur}) :
 *
 * <ul>
 *   <li>401 sans jeton, ou avec un jeton refusé (signature, émetteur, expiration), avec l'en-tête
 *       {@code WWW-Authenticate} de la RFC 6750 ;
 *   <li>403 quand la chaîne refuse l'accès ;
 *   <li>503 quand le jeton n'a pas pu être vérifié, par exemple parce que le Kernel ne répond pas
 *       et que ses clés publiques ne sont pas encore connues. Sans ce cas, Spring répondrait 500.
 * </ul>
 */
public class ReponsesSecurite
    implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler,
        ServerAuthenticationFailureHandler {

  private static final Logger LOGGER = LoggerFactory.getLogger(ReponsesSecurite.class);

  @Override
  public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException erreur) {
    boolean jetonRefuse = erreur instanceof OAuth2AuthenticationException;
    if (jetonRefuse) {
      LOGGER.debug("Jeton refusé : {}", erreur.getMessage());
    }
    exchange.getResponse().getHeaders().set(HttpHeaders.WWW_AUTHENTICATE,
        jetonRefuse ? "Bearer error=\"invalid_token\"" : "Bearer");
    return ecrire(exchange, HttpStatus.UNAUTHORIZED, jetonRefuse
        ? "Le jeton est invalide ou expiré."
        : "Un jeton d'accès est requis (en-tête Authorization: Bearer).");
  }

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException refus) {
    return ecrire(exchange, HttpStatus.FORBIDDEN, "Accès refusé.");
  }

  @Override
  public Mono<Void> onAuthenticationFailure(
      WebFilterExchange echange, AuthenticationException erreur) {
    if (erreur instanceof AuthenticationServiceException) {
      LOGGER.warn("Vérification du jeton impossible : {}", erreur.getMessage());
      return ecrire(echange.getExchange(), HttpStatus.SERVICE_UNAVAILABLE,
          "La vérification du jeton est momentanément impossible : réessayer dans un instant.");
    }
    return commence(echange.getExchange(), erreur);
  }

  private static Mono<Void> ecrire(ServerWebExchange exchange, HttpStatus statut, String message) {
    ServerHttpResponse reponse = exchange.getResponse();
    reponse.setStatusCode(statut);
    reponse.getHeaders().setContentType(MediaType.APPLICATION_JSON);
    byte[] corps = JsonMapper.shared()
        .writeValueAsBytes(ReponseErreur.corps(statut, message, null));
    return reponse.writeWith(Mono.just(reponse.bufferFactory().wrap(corps)));
  }
}
