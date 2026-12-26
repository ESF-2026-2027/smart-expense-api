package com.yowyob.smartexpense.adapter.in.web.budget;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.yowyob.smartexpense.domain.model.budget.SituationBudget;
import java.math.BigDecimal;

/**
 * Réponse à l'eShop avant un achat. L'API informe, elle ne bloque pas : même {@code DEPASSE},
 * l'achat reste possible.
 *
 * @param resteAEngager absent s'il n'y a pas de budget ; négatif si le budget est déjà dépassé
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
record BudgetDisponibleReponse(String categorie, Avis avis, BigDecimal resteAEngager) {

  enum Avis {
    /** Le montant tient dans le reste à engager. */
    SUFFISANT,
    /** Le montant dépasse le reste à engager. */
    DEPASSE,
    /** Aucun budget en cours pour cette catégorie. */
    SANS_BUDGET
  }

  static BudgetDisponibleReponse depuis(SituationBudget situation, BigDecimal montant) {
    return new BudgetDisponibleReponse(
        situation.budget().categorie(),
        situation.seraitDepassePar(montant) ? Avis.DEPASSE : Avis.SUFFISANT,
        situation.resteAEngager());
  }

  static BudgetDisponibleReponse sansBudget(String categorie) {
    return new BudgetDisponibleReponse(categorie, Avis.SANS_BUDGET, null);
  }
}
