package com.yowyob.smartexpense.adapter.in.web.budget;

import com.yowyob.smartexpense.domain.model.budget.BudgetEnCours;
import com.yowyob.smartexpense.domain.model.budget.SituationBudget;
import java.math.BigDecimal;
import java.time.LocalDate;

record SituationReponse(
    String categorie,
    LocalDate debut,
    LocalDate fin,
    BigDecimal alloue,
    BigDecimal consomme,
    BigDecimal engage,
    BigDecimal prevu,
    BigDecimal resteDisponible,
    BigDecimal resteAEngager) {

  static SituationReponse depuis(SituationBudget situation) {
    BudgetEnCours budget = situation.budget();
    return new SituationReponse(
        budget.categorie(),
        budget.debut(),
        budget.fin(),
        budget.alloue(),
        budget.consomme(),
        budget.engage(),
        situation.prevu(),
        situation.resteDisponible(),
        situation.resteAEngager());
  }
}
