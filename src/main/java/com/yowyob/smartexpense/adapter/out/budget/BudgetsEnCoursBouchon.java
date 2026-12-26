package com.yowyob.smartexpense.adapter.out.budget;

import com.yowyob.smartexpense.application.port.out.budget.BudgetsEnCoursPort;
import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/** Budgets d'exemple du mois en cours, en attendant le module S5. À supprimer avec lui. */
@Component
@Profile("bouchon")
public class BudgetsEnCoursBouchon implements BudgetsEnCoursPort {

  @Override
  public Flux<BudgetEnCours> enCours(UUID tenantId, UUID organisationId, LocalDate date) {
    return Flux.just(
        budget(date, "Déplacements", "400000", "120000", "35000"),
        budget(date, "Marketing", "500000", "425000", "0"),
        budget(date, "Fournitures", "200000", "215000", "12500"));
  }

  private static BudgetEnCours budget(
      LocalDate date, String categorie, String alloue, String consomme, String engage) {
    return new BudgetEnCours(
        categorie,
        date.with(TemporalAdjusters.firstDayOfMonth()),
        date.with(TemporalAdjusters.lastDayOfMonth()),
        new BigDecimal(alloue),
        new BigDecimal(consomme),
        new BigDecimal(engage));
  }
}
