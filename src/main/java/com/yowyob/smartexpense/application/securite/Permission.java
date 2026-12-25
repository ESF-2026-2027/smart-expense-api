package com.yowyob.smartexpense.application.securite;

/**
 * Matrice des permissions de SmartExpense (P2) : une constante par action protégée, avec le code
 * que le Kernel place dans le champ {@code permissions} du jeton.
 *
 * <p><b>Proposition</b> soumise à l'arbitrage ESF-019 (matrice RBAC signée par la MOA) : les codes
 * peuvent encore changer, pas le mécanisme. Un cas d'utilisation appelle
 * {@link ContexteUtilisateur#exiger(Permission)} avant d'agir, et un refus répond 403.
 *
 * <p>Le Kernel ne connaît ces codes qu'après l'approbation de notre catalogue : le propriétaire de
 * la ClientApplication soumet {@code docs/kernel/catalogue-permissions.json}, qui propose aussi les
 * rôles par défaut. Ajouter, renommer ou retirer une permission se fait dans les deux fichiers à
 * la fois ; un test vérifie qu'ils concordent.
 */
public enum Permission {

  /** Consulter toutes les dépenses de l'organisation. Chacun voit toujours les siennes. */
  DEPENSE_LIRE("smartexpense.depense.lire"),

  /** Saisir, modifier et soumettre ses propres dépenses. */
  DEPENSE_SAISIR("smartexpense.depense.saisir"),

  /** Valider ou rejeter une dépense soumise, avec un motif. */
  DEPENSE_VALIDER("smartexpense.depense.valider"),

  /** Annuler une dépense par une écriture de compensation (ESF-109). */
  DEPENSE_ANNULER("smartexpense.depense.annuler"),

  /** Joindre un justificatif à une dépense. */
  JUSTIFICATIF_DEPOSER("smartexpense.justificatif.deposer"),

  /** Consulter les budgets et leur situation. */
  BUDGET_LIRE("smartexpense.budget.lire"),

  /** Créer, modifier et clore les budgets. */
  BUDGET_GERER("smartexpense.budget.gerer"),

  /** Gérer les catégories de dépenses. */
  CATEGORIE_GERER("smartexpense.categorie.gerer"),

  /** Exporter les rapports et le tableau de bord. */
  RAPPORT_EXPORTER("smartexpense.rapport.exporter"),

  /** Consulter le journal des actions sensibles (ESF-177). */
  JOURNAL_LIRE("smartexpense.journal.lire");

  private final String code;

  Permission(String code) {
    this.code = code;
  }

  /** Le code tel qu'il figure dans le jeton. */
  public String code() {
    return code;
  }
}
