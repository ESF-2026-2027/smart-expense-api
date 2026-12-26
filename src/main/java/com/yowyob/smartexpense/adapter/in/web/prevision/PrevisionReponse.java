package com.yowyob.smartexpense.adapter.in.web.prevision;

import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

record PrevisionReponse(
    UUID id,
    String categorie,
    String libelle,
    BigDecimal montant,
    LocalDate datePrevue,
    StatutPrevision statut,
    UUID depenseId) {

  static PrevisionReponse depuis(Prevision prevision) {
    return new PrevisionReponse(
        prevision.id(),
        prevision.categorie(),
        prevision.libelle(),
        prevision.montant(),
        prevision.datePrevue(),
        prevision.statut(),
        prevision.depenseId());
  }
}
