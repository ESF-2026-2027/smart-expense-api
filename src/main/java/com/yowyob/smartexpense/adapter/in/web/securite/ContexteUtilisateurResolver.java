package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import org.springframework.core.MethodParameter;
import org.springframework.web.reactive.BindingContext;
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Fournit un {@link ContexteUtilisateur} à chaque contrôleur qui en déclare un en paramètre (K3,
 * P1).
 *
 * <p>Squelette, pas encore enregistré. À faire :
 *
 * <ol>
 *   <li>lire le jeton vérifié par Spring Security ({@code ReactiveSecurityContextHolder}) ;
 *   <li>construire le contexte avec les champs {@code sub}, {@code tenantId},
 *       {@code organizationId}, {@code agencyId} et {@code permissions} du jeton ;
 *   <li>enregistrer le résolveur dans un {@code WebFluxConfigurer}, par
 *       {@code configureArgumentResolvers} ;
 *   <li>en profil {@code local}, fournir un contexte fictif tant que la vérification du jeton
 *       n'est pas prête.
 * </ol>
 */
public class ContexteUtilisateurResolver implements HandlerMethodArgumentResolver {

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return ContexteUtilisateur.class.equals(parameter.getParameterType());
  }

  @Override
  public Mono<Object> resolveArgument(
      MethodParameter parameter, BindingContext bindingContext, ServerWebExchange exchange) {
    return Mono.error(new UnsupportedOperationException("À écrire : P1, K3"));
  }
}
