package com.yowyob.smartexpense.adapter.in.web.prevision;

import static com.yowyob.smartexpense.adapter.in.web.ContexteDeTest.CONTEXTE;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.adapter.in.web.ContexteDeTest;
import com.yowyob.smartexpense.application.erreur.IntrouvableException;
import com.yowyob.smartexpense.application.port.in.prevision.GererPrevisionsUseCase;
import com.yowyob.smartexpense.application.port.in.prevision.PrevisionCommande;
import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.ConflitException;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class PrevisionControllerTest {

  private static final LocalDate DATE = LocalDate.of(2027, 1, 15);
  private static final String CORPS = """
      {"categorie":"IT","libelle":"Serveur","montant":1000.50,"datePrevue":"2027-01-15"}""";

  private GererPrevisionsUseCase previsions;
  private WebTestClient client;

  private static Prevision prevision() {
    return Prevision.creer(CONTEXTE.tenantId(), CONTEXTE.organisationId(), "awa", "IT", "Serveur",
        new BigDecimal("1000.50"), DATE, DATE);
  }

  @BeforeEach
  void preparer() {
    previsions = mock(GererPrevisionsUseCase.class);
    client = ContexteDeTest.client(new PrevisionController(previsions));
  }

  private WebTestClient.ResponseSpec annuler() {
    return client.post().uri("/api/previsions/{id}/annulation", UUID.randomUUID()).exchange();
  }

  @Test
  void creerRepond201SansExposerLOrganisation() {
    when(previsions.creer(CONTEXTE,
        new PrevisionCommande("IT", "Serveur", new BigDecimal("1000.50"), DATE)))
        .thenReturn(Mono.just(prevision()));

    client.post().uri("/api/previsions").contentType(MediaType.APPLICATION_JSON).bodyValue(CORPS)
        .exchange()
        .expectStatus().isCreated()
        .expectBody()
        .jsonPath("$.montant").isEqualTo(1000.50)
        .jsonPath("$.datePrevue").isEqualTo("2027-01-15")
        .jsonPath("$.statut").isEqualTo("PREVUE")
        .jsonPath("$.tenantId").doesNotExist();
  }

  @Test
  void listerFiltreParStatut() {
    when(previsions.lister(CONTEXTE, StatutPrevision.PREVUE, 0, 50))
        .thenReturn(Flux.just(prevision()));

    client.get().uri("/api/previsions?statut=PREVUE").exchange()
        .expectStatus().isOk()
        .expectBody().jsonPath("$.length()").isEqualTo(1);
  }

  @Test
  void refuseUnePageDemesureeOuUnStatutInconnu() {
    client.get().uri("/api/previsions?taille=5000").exchange().expectStatus().isBadRequest();
    client.get().uri("/api/previsions?page=-1").exchange().expectStatus().isBadRequest();
    client.get().uri("/api/previsions?statut=PERDUE").exchange().expectStatus().isBadRequest();
    verifyNoInteractions(previsions);
  }

  @Test
  void traduitLesRefus() {
    when(previsions.annuler(eq(CONTEXTE), any()))
        .thenReturn(Mono.error(new AccesRefuseException(Permission.BUDGET_GERER)))
        .thenReturn(Mono.error(new IntrouvableException("Prévision introuvable.")))
        .thenReturn(Mono.error(new ConflitException("Déjà annulée.")))
        .thenReturn(Mono.error(new OptimisticLockingFailureException("version")));

    annuler().expectStatus().isForbidden();
    annuler().expectStatus().isNotFound();
    annuler().expectStatus().isEqualTo(409).expectBody()
        .jsonPath("$.message").isEqualTo("Déjà annulée.");
    annuler().expectStatus().isEqualTo(409);
  }

  @Test
  void uneMethodeNonPermiseRepond405() {
    client.delete().uri("/api/previsions").exchange().expectStatus().isEqualTo(405);
  }
}
