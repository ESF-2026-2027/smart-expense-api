package com.yowyob.smartexpense.adapter.in.web.organisation;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.yowyob.smartexpense.adapter.in.web.ApiExceptionHandler;
import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.adapter.in.web.securite.ContexteUtilisateurResolver;
import com.yowyob.smartexpense.adapter.out.kernel.bouchon.OrganisationBouchon;
import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import com.yowyob.smartexpense.application.port.out.kernel.OrganisationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.service.OrganisationApplicationService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** {@code GET /api/moi/organisation}, avec le bouchon ou un Kernel qui échoue. */
class MonOrganisationControllerTest {

  private static final String TENANT = "aaaaaaaa-0000-0000-0000-000000000001";
  private static final String ORGANISATION = "bbbbbbbb-0000-0000-0000-000000000002";

  private static WebTestClient client(OrganisationPort port) {
    return WebTestClient
        .bindToController(new MonOrganisationController(new OrganisationApplicationService(port)))
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(resolveurs -> resolveurs.addCustomResolver(
            new ContexteUtilisateurResolver()))
        .apply(springSecurity())
        .configureClient()
        .build()
        .mutateWith(mockJwt().jwt(jeton -> jeton
            .subject("utilisateur-1")
            .claim("tenantId", TENANT)
            .claim("organizationId", ORGANISATION)));
  }

  @Test
  void lOrganisationEtSesAgencesLeSiegeEnPremier() {
    client(new OrganisationBouchon()).get().uri("/api/moi/organisation")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.id").isEqualTo(ORGANISATION)
        .jsonPath("$.nom").isEqualTo("Organisation d'essai")
        .jsonPath("$.agences.length()").isEqualTo(2)
        .jsonPath("$.agences[0].siege").isEqualTo(true)
        .jsonPath("$.agences[0].id").isEqualTo(OrganisationBouchon.SIEGE.toString());
  }

  @Test
  void uneOrganisationInconnueDuKernelDonne404() {
    client(new PortVide()).get().uri("/api/moi/organisation")
        .exchange()
        .expectStatus().isNotFound()
        .expectBody()
        .jsonPath("$.message").isEqualTo("Organisation introuvable dans le Kernel.");
  }

  @Test
  void unRefusDuKernelEn401NArrivePasTelQuel() {
    client(new PortEnErreur(401)).get().uri("/api/moi/organisation")
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.BAD_GATEWAY)
        .expectHeader().doesNotExist("WWW-Authenticate")
        .expectBody()
        .jsonPath("$.status").isEqualTo(502);
  }

  /** Un Kernel qui ne connaît pas l'organisation. */
  private static final class PortVide implements OrganisationPort {

    @Override
    public Mono<Organisation> organisation(ContexteUtilisateur contexte) {
      return Mono.empty();
    }

    @Override
    public Flux<Agence> agences(ContexteUtilisateur contexte) {
      return Flux.empty();
    }
  }

  /** Un Kernel qui répond par un statut d'erreur. */
  private record PortEnErreur(int statut) implements OrganisationPort {

    @Override
    public Mono<Organisation> organisation(ContexteUtilisateur contexte) {
      return Mono.error(new KernelApiException(statut, "Kernel /api/organizations a répondu"));
    }

    @Override
    public Flux<Agence> agences(ContexteUtilisateur contexte) {
      return Flux.just(new Agence(UUID.randomUUID(), "A", "A", true, false));
    }
  }
}
