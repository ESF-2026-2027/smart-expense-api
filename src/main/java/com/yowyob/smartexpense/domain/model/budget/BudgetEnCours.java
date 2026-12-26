package com.yowyob.smartexpense.domain.model.budget;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Budget d'une catégorie sur une période, tel que le module S5 (P6) le fournit : sans les
 * prévisions, ajoutées par {@link SituationBudget}.
 *
 * @param fin dernier jour de la période, inclus
 * @param consomme dépenses validées
 * @param engage dépenses soumises, en attente de validation
 */
public record BudgetEnCours(
    String categorie,
    LocalDate debut,
    LocalDate fin,
    BigDecimal alloue,
    BigDecimal consomme,
    BigDecimal engage) {
}
