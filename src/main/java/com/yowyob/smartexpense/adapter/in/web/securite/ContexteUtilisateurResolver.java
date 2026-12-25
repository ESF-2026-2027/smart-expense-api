package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.reactive.BindingContext;
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Fournit un {@link ContexteUtilisateur} à chaque contrôleur qui en déclare un en paramètre (K3,
 * P1), à partir du jeton que Spring Security a vérifié. Enregistré par
 * {@link ContexteUtilisateurConfiguration}.
 *
 * <pre>{@code
 * Mono<DepenseReponse> creer(ContexteUtilisateur ctx, @Valid @RequestBody CreerDepenseRequete requete) {
 *   return creerDepense.executer(ctx, requete.versCommande()).map(DepenseReponse::depuis);
 * }
 * }</pre>
 *
 * <p>Jeton sans organisation : 403 ({@link JetonIncompletException}).
 */
public class ContexteUtilisateurResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return ContexteUtilisateur.class.equals(parameter.getParameterType());
  }

  @Override
  public Mono<Object> resolveArgument(
      MethodParameter parameter, BindingContext bindingContext, ServerWebExchange exchange) {
    return ReactiveSecurityContextHolder.getContext()
        .map(SecurityContext::getAuthentication)
        .map(Authentication::getPrincipal)
        .ofType(Jwt.class)
        .<Object>map(LecteurDeJeton::lire)
        .switchIfEmpty(Mono.error(() -> new ResponseStatusException(
            HttpStatus.UNAUTHORIZED, "Un jeton d'accès est requis.")));
  }
}
