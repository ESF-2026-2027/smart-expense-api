package com.yowyob.smartexpense.adapter.in.web.budget;

import static com.yowyob.smartexpense.adapter.in.web.ContexteDeTest.CONTEXTE;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.adapter.in.web.ContexteDeTest;
import com.yowyob.smartexpense.application.port.in.budget.ConsulterSituationUseCase;
import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import com.yowyob.smartexpense.domain.model.budget.SituationBudget;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

class BudgetDisponibleControllerTest {

  private WebTestClient client;

  @BeforeEach
  void preparer() {
    SituationBudget it = new SituationBudget(
        new BudgetEnCours("IT", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31),
            new BigDecimal("1000"), new BigDecimal("400"), new BigDecimal("100")),
        new BigDecimal("200"));
    ConsulterSituationUseCase situations = mock(ConsulterSituationUseCase.class);
    when(situations.situations(CONTEXTE)).thenReturn(Flux.just(it));
    when(situations.situation(CONTEXTE, "IT")).thenReturn(Mono.just(it));
    when(situations.situation(CONTEXTE, "RH")).thenReturn(Mono.empty());
    client = ContexteDeTest.client(new BudgetDisponibleController(situations));
  }

  private WebTestClient.BodyContentSpec disponible(String categorie, String montant) {
    return client.get()
        .uri("/api/budgets/disponible?categorie={c}&montant={m}", categorie, montant)
        .exchange().expectStatus().isOk().expectBody();
  }

  @Test
  void detailleLaSituation() {
    client.get().uri("/api/budgets/situations").exchange().expectBody()
        .jsonPath("$[0].resteDisponible").isEqualTo(600)
        .jsonPath("$[0].resteAEngager").isEqualTo(300)
        .jsonPath("$[0].fin").isEqualTo("2026-12-31");
  }

  @Test
  void signaleUnDepassementSansBloquer() {
    disponible("IT", "300").jsonPath("$.avis").isEqualTo("SUFFISANT");
    disponible("IT", "300.01").jsonPath("$.avis").isEqualTo("DEPASSE");
  }

  @Test
  void ditQuandAucunBudgetNeCouvreLaCategorie() {
    disponible("RH", "10")
        .jsonPath("$.avis").isEqualTo("SANS_BUDGET")
        .jsonPath("$.resteAEngager").doesNotExist();
  }

  @Test
  void refuseUnMontantInvalide() {
    client.get().uri("/api/budgets/disponible?categorie=IT&montant=-5").exchange()
        .expectStatus().isBadRequest();
    client.get().uri("/api/budgets/disponible?categorie=IT").exchange()
        .expectStatus().isBadRequest();
  }
}
