package com.yowyob.smartexpense.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.Permission;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

  /** Le client ne voit pas le statut du Kernel, mais ce qu'il signifie pour lui. */
  @ParameterizedTest
  @CsvSource({"400, 502", "401, 502", "403, 403", "404, 404", "409, 502", "429, 503",
      "500, 502", "502, 502", "503, 503", "504, 504"})
  void statutDuKernelTraduitPourLeClient(int statutKernel, int statutClient) {
    assertThat(ApiExceptionHandler.statutPourLeClient(statutKernel).value())
        .isEqualTo(statutClient);
  }

  /** Un 401 du Kernel arrivé tel quel ferait croire au front que sa session est finie. */
  @Test
  void unRefusDuKernelEn401DevientUne502SansDetail() {
    client.get().uri("/kernel/401")
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY)
        .expectHeader().doesNotExist("WWW-Authenticate")
        .expectBody()
        .jsonPath("$.status").isEqualTo(502)
        .jsonPath("$.message").isEqualTo("Le Kernel a renvoyé une réponse inattendue.")
        .jsonPath("$.details").doesNotExist();
  }

  @Test
  void unKernelIndisponibleInviteAReessayer() {
    client.get().uri("/kernel/503")
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
        .expectBody()
        .jsonPath("$.message")
        .isEqualTo("Le Kernel est momentanément indisponible : réessayer dans un instant.");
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

    @GetMapping("/kernel/{statut}")
    Mono<String> kernel(@PathVariable int statut) {
      return Mono.error(new KernelApiException(statut, "Kernel /api/essai a répondu " + statut));
    }

    @GetMapping("/panne")
    Mono<String> panne() {
      return Mono.error(new IllegalStateException("détail interne à ne pas montrer"));
    }
  }
}
