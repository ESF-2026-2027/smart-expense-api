package com.yowyob.smartexpense.domain.model.budget;

import java.math.BigDecimal;

/**
 * Situation d'un budget (UC-32).
 *
 * <ul>
 *   <li>reste disponible = alloué − consommé : ce qui n'est pas encore dépensé ;
 *   <li>reste à engager = alloué − consommé − engagé − prévu : ce qui peut encore être promis.
 * </ul>
 *
 * Un reste négatif est un dépassement : il est signalé, jamais bloqué.
 *
 * @param prevu prévisions encore à l'état PREVUE sur la période du budget
 */
public record SituationBudget(BudgetEnCours budget, BigDecimal prevu) {

  public BigDecimal resteDisponible() {
    return budget.alloue().subtract(budget.consomme());
  }

  public BigDecimal resteAEngager() {
    return resteDisponible().subtract(budget.engage()).subtract(prevu);
  }

  /** Un montant égal au reste passe encore : le budget est alors épuisé, pas dépassé. */
  public boolean seraitDepassePar(BigDecimal montant) {
    return montant.compareTo(resteAEngager()) > 0;
  }
}
