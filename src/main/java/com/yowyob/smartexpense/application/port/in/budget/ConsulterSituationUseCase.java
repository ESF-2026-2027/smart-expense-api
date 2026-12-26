package com.yowyob.smartexpense.application.port.in.budget;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.domain.model.budget.SituationBudget;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Situation des budgets en cours (UC-29, UC-32), dépenses prévisionnelles comprises. */
public interface ConsulterSituationUseCase {

  Flux<SituationBudget> situations(ContexteUtilisateur ctx);

  /** Vide si aucun budget en cours ne couvre cette catégorie. */
  Mono<SituationBudget> situation(ContexteUtilisateur ctx, String categorie);
}
