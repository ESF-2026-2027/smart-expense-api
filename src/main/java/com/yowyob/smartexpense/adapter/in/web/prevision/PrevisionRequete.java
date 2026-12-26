package com.yowyob.smartexpense.adapter.in.web.prevision;

import com.yowyob.smartexpense.application.port.in.prevision.PrevisionCommande;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Les règles sont dans le domaine (Prevision), qui répond 400 avec un message clair. */
record PrevisionRequete(String categorie, String libelle, BigDecimal montant, LocalDate datePrevue) {

  PrevisionCommande versCommande() {
    return new PrevisionCommande(categorie, libelle, montant, datePrevue);
  }
}
