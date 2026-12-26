package com.yowyob.smartexpense.adapter.in.web;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.Set;
import java.util.UUID;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.BindingContext;
import org.springframework.web.reactive.result.method.HandlerMethodArgumentResolver;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/** Client de test lié à un contrôleur, avec un utilisateur connu et le format d'erreur de l'API. */
public final class ContexteDeTest {

  public static final ContexteUtilisateur CONTEXTE =
      new ContexteUtilisateur("awa", UUID.randomUUID(), UUID.randomUUID(), null, Set.of());

  private ContexteDeTest() {
  }

  public static WebTestClient client(Object controleur) {
    return WebTestClient.bindToController(controleur)
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(resolveurs -> resolveurs.addCustomResolver(new Resolveur()))
        .build();
  }

  private static class Resolveur implements HandlerMethodArgumentResolver {
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
      return ContexteUtilisateur.class.equals(parameter.getParameterType());
    }

    @Override
    public Mono<Object> resolveArgument(
        MethodParameter parameter, BindingContext contexte, ServerWebExchange exchange) {
      return Mono.just(CONTEXTE);
    }
  }
}
