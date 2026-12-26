package com.yowyob.smartexpense.application.service.budget;

import com.yowyob.smartexpense.application.port.in.budget.ConsulterSituationUseCase;
import com.yowyob.smartexpense.application.port.out.budget.BudgetsEnCoursPort;
import com.yowyob.smartexpense.application.port.out.prevision.PrevisionRepositoryPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.application.service.prevision.PrevisionApplicationService;
import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import com.yowyob.smartexpense.domain.model.budget.SituationBudget;
import java.time.LocalDate;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Profil {@code bouchon} : à retirer, ici et dans BudgetDisponibleController, quand P6 fournit BudgetsEnCoursPort. */
@Service
@Profile("bouchon")
public class SituationBudgetService implements ConsulterSituationUseCase {

  private final BudgetsEnCoursPort budgets;
  private final PrevisionRepositoryPort previsions;

  public SituationBudgetService(BudgetsEnCoursPort budgets, PrevisionRepositoryPort previsions) {
    this.budgets = budgets;
    this.previsions = previsions;
  }

  @Override
  public Flux<SituationBudget> situations(ContexteUtilisateur ctx) {
    return enCours(ctx).flatMapSequential(budget -> avecPrevisions(ctx, budget));
  }

  @Override
  public Mono<SituationBudget> situation(ContexteUtilisateur ctx, String categorie) {
    return enCours(ctx)
        .filter(budget -> budget.categorie().equals(categorie))
        .next()
        .flatMap(budget -> avecPrevisions(ctx, budget));
  }

  private Flux<BudgetEnCours> enCours(ContexteUtilisateur ctx) {
    return Flux.defer(() -> {
      ctx.exiger(Permission.BUDGET_LIRE);
      return budgets.enCours(
          ctx.tenantId(), ctx.organisationId(), LocalDate.now(PrevisionApplicationService.FUSEAU));
    });
  }

  private Mono<SituationBudget> avecPrevisions(ContexteUtilisateur ctx, BudgetEnCours budget) {
    return previsions
        .totalPrevu(
            ctx.tenantId(), ctx.organisationId(), budget.categorie(), budget.debut(), budget.fin())
        .map(prevu -> new SituationBudget(budget, prevu));
  }
}
