package com.yowyob.smartexpense.application.port.out.budget;

import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import java.time.LocalDate;
import java.util.UUID;
import reactor.core.publisher.Flux;

/**
 * Ce que la situation demande au module des budgets (S5, P6) : les budgets dont la période
 * contient cette date, un seul par catégorie, avec le consommé et l'engagé calculés en SQL.
 *
 * <p>P6 l'implémente dans adapter/out/persistence/budget. En attendant, seul
 * {@code BudgetsEnCoursBouchon} répond, sous le profil {@code bouchon}.
 */
public interface BudgetsEnCoursPort {

  Flux<BudgetEnCours> enCours(UUID tenantId, UUID organisationId, LocalDate date);
}
