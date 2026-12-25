package com.yowyob.smartexpense.adapter.in.web;

import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.Permission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/** Statut et forme des erreurs que les cas d'utilisation lèvent le plus souvent. */
class ApiExceptionHandlerTest {

  private WebTestClient client;

  @BeforeEach
  void preparer() {
    client = WebTestClient.bindToController(new ControleurQuiEchoue())
        .controllerAdvice(new ApiExceptionHandler())
        .configureClient()
        .build();
  }

  @Test
  void permissionAbsenteDonne403AvecLaPermissionRequise() {
    client.get().uri("/refus")
        .exchange()
        .expectStatus().isForbidden()
        .expectBody()
        .jsonPath("$.success").isEqualTo(false)
        .jsonPath("$.status").isEqualTo(403)
        .jsonPath("$.details.permission").isEqualTo("smartexpense.depense.valider");
  }

  @Test
  void statutChoisiParLeCodeEstGarde() {
    client.get().uri("/introuvable")
        .exchange()
        .expectStatus().isNotFound()
        .expectBody()
        .jsonPath("$.status").isEqualTo(404)
        .jsonPath("$.message").isEqualTo("Dépense introuvable.");
  }

  @Test
  void erreurInattendueDonne500SansDetailInterne() {
    client.get().uri("/panne")
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR)
        .expectBody()
        .jsonPath("$.message").isEqualTo("Une erreur interne est survenue.");
  }

  @RestController
  static class ControleurQuiEchoue {

    @GetMapping("/refus")
    Mono<String> refus() {
      return Mono.error(new AccesRefuseException(Permission.DEPENSE_VALIDER));
    }

    @GetMapping("/introuvable")
    Mono<String> introuvable() {
      return Mono.error(new ResponseStatusException(HttpStatus.NOT_FOUND, "Dépense introuvable."));
    }

    @GetMapping("/panne")
    Mono<String> panne() {
      return Mono.error(new IllegalStateException("détail interne à ne pas montrer"));
    }
  }
}
