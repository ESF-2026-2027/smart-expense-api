package com.yowyob.smartexpense.application.service.budget;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.application.port.out.budget.BudgetsEnCoursPort;
import com.yowyob.smartexpense.application.port.out.prevision.PrevisionRepositoryPort;
import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SituationBudgetServiceTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID ORGANISATION = UUID.randomUUID();
  private static final LocalDate DEBUT = LocalDate.of(2026, 12, 1);
  private static final LocalDate FIN = LocalDate.of(2026, 12, 31);

  private SituationBudgetService service;

  private static ContexteUtilisateur avec(Permission... permissions) {
    return new ContexteUtilisateur("awa", TENANT, ORGANISATION, null,
        Arrays.stream(permissions).map(Permission::code).collect(Collectors.toSet()));
  }

  private static BudgetEnCours budget(String categorie) {
    return new BudgetEnCours(
        categorie, DEBUT, FIN, new BigDecimal("1000"), BigDecimal.ZERO, BigDecimal.ZERO);
  }

  @BeforeEach
  void preparer() {
    BudgetsEnCoursPort budgets = mock(BudgetsEnCoursPort.class);
    PrevisionRepositoryPort previsions = mock(PrevisionRepositoryPort.class);
    when(budgets.enCours(eq(TENANT), eq(ORGANISATION), any()))
        .thenReturn(Flux.just(budget("IT"), budget("RH")));
    when(previsions.totalPrevu(TENANT, ORGANISATION, "IT", DEBUT, FIN))
        .thenReturn(Mono.just(new BigDecimal("300")).delayElement(Duration.ofMillis(50)));
    when(previsions.totalPrevu(TENANT, ORGANISATION, "RH", DEBUT, FIN))
        .thenReturn(Mono.just(BigDecimal.ZERO));
    service = new SituationBudgetService(budgets, previsions);
  }

  @Test
  void ajouteLesPrevisionsDeLaPeriodeEtGardeLOrdre() {
    StepVerifier.create(service.situations(avec(Permission.BUDGET_LIRE)))
        .assertNext(it -> {
          assertThat(it.budget().categorie()).isEqualTo("IT");
          assertThat(it.resteAEngager()).isEqualByComparingTo("700");
        })
        .assertNext(rh -> assertThat(rh.resteAEngager()).isEqualByComparingTo("1000"))
        .verifyComplete();
  }

  @Test
  void uneCategorieSansBudgetNeDonneRien() {
    StepVerifier.create(service.situation(avec(Permission.BUDGET_LIRE), "Marketing")).verifyComplete();
  }

  @Test
  void exigeLaPermissionDeLecture() {
    StepVerifier.create(service.situations(avec(Permission.BUDGET_GERER)))
        .verifyError(AccesRefuseException.class);
  }
}
