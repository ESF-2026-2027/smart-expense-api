package com.yowyob.smartexpense.application.port.in.prevision;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Ce que l'utilisateur saisit pour créer ou modifier une prévision. */
public record PrevisionCommande(
    String categorie, String libelle, BigDecimal montant, LocalDate datePrevue) {
}
