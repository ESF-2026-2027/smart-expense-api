package com.yowyob.smartexpense.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.Permission;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.validation.MapBindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.support.WebExchangeBindException;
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

  /** Chaque champ fautif et son message, pour que le front les affiche à côté des champs. */
  @Test
  void champsInvalidesDonnent400AvecChaqueChamp() {
    client.post().uri("/saisies")
        .bodyValue(Map.of("libelle", " ", "montant", -5))
        .exchange()
        .expectStatus().isBadRequest()
        .expectBody()
        .jsonPath("$.status").isEqualTo(400)
        .jsonPath("$.message").isEqualTo("La requête est invalide.")
        .jsonPath("$.details.libelle").isEqualTo("Le libellé est obligatoire.")
        .jsonPath("$.details.montant").isEqualTo("Le montant doit être positif.");
  }

  /**
   * Une contrainte sur un paramètre passe par la validation de méthode, qui rapporte aussi les
   * champs du corps. Le paramètre garde le nom que le client écrit (n), pas celui du code.
   */
  @Test
  void contrainteSurUnParametreDonneAussiLeDetail() {
    client.post().uri("/saisies-limitees?n=50")
        .bodyValue(Map.of("libelle", " ", "montant", 10))
        .exchange()
        .expectStatus().isBadRequest()
        .expectBody()
        .jsonPath("$.message").isEqualTo("La requête est invalide.")
        .jsonPath("$.details.n").isEqualTo("Dix au plus.")
        .jsonPath("$.details.libelle").isEqualTo("Le libellé est obligatoire.")
        .jsonPath("$.details.montant").doesNotExist();
  }

  /** Une contrainte sur toute la requête dit ce qui ne va pas mieux que le message général. */
  @Test
  void uneErreurSurToutLaRequeteDevientLeMessage() throws NoSuchMethodException {
    MapBindingResult erreurs = new MapBindingResult(new HashMap<>(), "saisie");
    erreurs.reject("Periode", "La date de fin précède la date de début.");
    erreurs.rejectValue("libelle", "NotBlank", "Le libellé est obligatoire.");
    MethodParameter parametre = new MethodParameter(
        ControleurQuiEchoue.class.getDeclaredMethod("saisir", Saisie.class), 0);

    ResponseEntity<Map<String, Object>> reponse = new ApiExceptionHandler()
        .handleValidation(new WebExchangeBindException(parametre, erreurs))
        .block();

    assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(reponse.getBody())
        .containsEntry("message", "La date de fin précède la date de début.")
        .containsEntry("details", Map.of("libelle", "Le libellé est obligatoire."));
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

    @PostMapping("/saisies")
    Mono<String> saisir(@Valid @RequestBody Saisie saisie) {
      return Mono.just("enregistrée");
    }

    @PostMapping("/saisies-limitees")
    Mono<String> saisirAvecLimite(
        @RequestParam(name = "n", defaultValue = "1") @Max(value = 10, message = "Dix au plus.") int nombre,
        @Valid @RequestBody Saisie saisie) {
      return Mono.just("enregistrée");
    }
  }

  record Saisie(
      @NotBlank(message = "Le libellé est obligatoire.") String libelle,
      @NotNull(message = "Le montant est obligatoire.")
      @Positive(message = "Le montant doit être positif.") BigDecimal montant) {
  }
}
