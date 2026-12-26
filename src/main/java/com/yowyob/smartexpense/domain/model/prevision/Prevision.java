package com.yowyob.smartexpense.domain.model.prevision;

import com.yowyob.smartexpense.domain.model.ConflitException;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Dépense prévue (S7) : elle réserve une part du budget jusqu'à ce qu'une dépense réelle la
 * remplace ou qu'elle soit annulée.
 *
 * @param depenseId la dépense réelle, renseignée seulement si la prévision est réalisée
 * @param version verrou optimiste, {@code null} tant que la prévision n'est pas enregistrée
 */
public record Prevision(
    UUID id,
    UUID tenantId,
    UUID organisationId,
    String auteurId,
    String categorie,
    String libelle,
    BigDecimal montant,
    LocalDate datePrevue,
    StatutPrevision statut,
    UUID depenseId,
    Instant creeLe,
    Long version) {

  /** Plus grand montant que garde la colonne numeric(14,2). */
  private static final BigDecimal MONTANT_MAXIMAL = new BigDecimal("999999999999.99");

  public static Prevision creer(
      UUID tenantId,
      UUID organisationId,
      String auteurId,
      String categorie,
      String libelle,
      BigDecimal montant,
      LocalDate datePrevue,
      LocalDate aujourdhui) {
    verifierDate(datePrevue, aujourdhui);
    return new Prevision(
        UUID.randomUUID(),
        tenantId,
        organisationId,
        auteurId,
        texte(categorie, "La catégorie", 100),
        texte(libelle, "Le libellé", 200),
        verifierMontant(montant),
        datePrevue,
        StatutPrevision.PREVUE,
        null,
        Instant.now(),
        null);
  }

  /** Une date passée reste acceptée si elle n'a pas changé : on peut corriger une prévision en retard. */
  public Prevision modifier(
      String categorie,
      String libelle,
      BigDecimal montant,
      LocalDate datePrevue,
      LocalDate aujourdhui) {
    exigerPrevue("modifiée");
    if (!this.datePrevue.equals(datePrevue)) {
      verifierDate(datePrevue, aujourdhui);
    }
    return new Prevision(
        id,
        tenantId,
        organisationId,
        auteurId,
        texte(categorie, "La catégorie", 100),
        texte(libelle, "Le libellé", 200),
        verifierMontant(montant),
        datePrevue,
        statut,
        depenseId,
        creeLe,
        version);
  }

  public Prevision annuler() {
    exigerPrevue("annulée");
    return avecStatut(StatutPrevision.ANNULEE, null);
  }

  /** La dépense réelle remplace la prévision, qui ne compte plus dans le budget. */
  public Prevision realiser(UUID depenseId) {
    exigerPrevue("réalisée");
    return avecStatut(StatutPrevision.REALISEE, Objects.requireNonNull(depenseId));
  }

  private Prevision avecStatut(StatutPrevision nouveau, UUID depense) {
    return new Prevision(
        id, tenantId, organisationId, auteurId, categorie, libelle, montant, datePrevue, nouveau,
        depense, creeLe, version);
  }

  private void exigerPrevue(String action) {
    if (statut != StatutPrevision.PREVUE) {
      throw new ConflitException(
          "Cette prévision est déjà "
              + (statut == StatutPrevision.REALISEE ? "réalisée" : "annulée")
              + " : elle ne peut plus être " + action + ".");
    }
  }

  private static String texte(String valeur, String nom, int maximum) {
    if (valeur == null || valeur.isBlank()) {
      throw new IllegalArgumentException(nom + " est obligatoire.");
    }
    String propre = valeur.strip();
    if (propre.length() > maximum) {
      throw new IllegalArgumentException(nom + " dépasse " + maximum + " caractères.");
    }
    return propre;
  }

  private static BigDecimal verifierMontant(BigDecimal montant) {
    if (montant == null || montant.signum() <= 0) {
      throw new IllegalArgumentException("Le montant doit être positif.");
    }
    if (montant.compareTo(MONTANT_MAXIMAL) > 0) {
      throw new IllegalArgumentException("Le montant est trop grand.");
    }
    if (montant.stripTrailingZeros().scale() > 2) {
      throw new IllegalArgumentException("Le montant a au plus deux décimales.");
    }
    return montant.setScale(2);
  }

  private static void verifierDate(LocalDate datePrevue, LocalDate aujourdhui) {
    if (datePrevue == null) {
      throw new IllegalArgumentException("La date prévue est obligatoire.");
    }
    if (datePrevue.isBefore(aujourdhui)) {
      throw new IllegalArgumentException("La date prévue est déjà passée.");
    }
  }
}
