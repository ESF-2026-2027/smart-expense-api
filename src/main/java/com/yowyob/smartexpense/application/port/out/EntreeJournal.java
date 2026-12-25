package com.yowyob.smartexpense.application.port.out;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Une ligne du journal des actions sensibles : qui a fait quoi, sur quel objet, quand, et ce qui a
 * changé. Le registre ESF exige cette trace pour chaque transition.
 *
 * <pre>{@code
 * EntreeJournal entree = EntreeJournal.par(ctx)
 *     .action("depense.rejetee")
 *     .objet("depense", depense.id())
 *     .etats("SOUMISE", "REJETEE")
 *     .motif(motif)
 *     .construire();
 * }</pre>
 *
 * @param id identifiant de la ligne, donné à l'enregistrement
 * @param tenantId le tenant de l'action
 * @param organisationId l'organisation de l'action
 * @param auteur l'utilisateur (champ {@code sub} du jeton), ou {@code service:<nom>}
 * @param action ce qui s'est passé, au passé : {@code depense.validee}, {@code budget.modifie}
 * @param objetType le type de l'objet : {@code depense}, {@code budget}
 * @param objetId l'identifiant de l'objet
 * @param etatAvant l'état avant, ou {@code null} pour une création
 * @param etatApres l'état après, ou {@code null} pour une suppression
 * @param motif la raison donnée, par exemple celle d'un rejet, ou {@code null}
 * @param sourceId l'événement ou la commande d'origine, par exemple une commande eShop, ou
 *     {@code null}
 * @param correlationId l'identifiant de la requête d'origine ({@code X-Correlation-Id}), donné à
 *     l'enregistrement
 * @param horodatage le moment de l'action, donné à l'enregistrement
 */
public record EntreeJournal(
    UUID id,
    UUID tenantId,
    UUID organisationId,
    String auteur,
    String action,
    String objetType,
    String objetId,
    String etatAvant,
    String etatApres,
    String motif,
    String sourceId,
    String correlationId,
    Instant horodatage) {

  public EntreeJournal {
    Objects.requireNonNull(tenantId, "tenantId est obligatoire");
    Objects.requireNonNull(organisationId, "organisationId est obligatoire");
    exiger(auteur, "auteur");
    exiger(action, "action");
    exiger(objetType, "objetType");
    exiger(objetId, "objetId");
  }

  /** Une action d'un utilisateur, dans son contexte de travail. */
  public static Redaction par(ContexteUtilisateur contexte) {
    return new Redaction(contexte.tenantId(), contexte.organisationId(), contexte.utilisateurId());
  }

  /** Une action d'un service sans utilisateur : un événement reçu, une tâche planifiée. */
  public static Redaction parService(String service, UUID tenantId, UUID organisationId) {
    exiger(service, "service");
    return new Redaction(tenantId, organisationId, "service:" + service);
  }

  /** La même entrée, complétée par l'adaptateur au moment de l'enregistrer. */
  public EntreeJournal enregistree(UUID nouvelId, String correlation, Instant moment) {
    return new EntreeJournal(nouvelId, tenantId, organisationId, auteur, action, objetType, objetId,
        etatAvant, etatApres, motif, sourceId, correlation, moment);
  }

  private static void exiger(String valeur, String nom) {
    if (valeur == null || valeur.isBlank()) {
      throw new IllegalArgumentException(nom + " est obligatoire");
    }
  }

  /** Rédaction d'une entrée, champ par champ. */
  public static final class Redaction {

    private final UUID tenantId;
    private final UUID organisationId;
    private final String auteur;
    private String action;
    private String objetType;
    private String objetId;
    private String etatAvant;
    private String etatApres;
    private String motif;
    private String sourceId;

    private Redaction(UUID tenantId, UUID organisationId, String auteur) {
      this.tenantId = tenantId;
      this.organisationId = organisationId;
      this.auteur = auteur;
    }

    public Redaction action(String action) {
      this.action = action;
      return this;
    }

    public Redaction objet(String type, Object id) {
      this.objetType = type;
      this.objetId = id == null ? null : id.toString();
      return this;
    }

    public Redaction etats(String avant, String apres) {
      this.etatAvant = avant;
      this.etatApres = apres;
      return this;
    }

    public Redaction motif(String motif) {
      this.motif = motif;
      return this;
    }

    public Redaction source(String sourceId) {
      this.sourceId = sourceId;
      return this;
    }

    public EntreeJournal construire() {
      return new EntreeJournal(null, tenantId, organisationId, auteur, action, objetType, objetId,
          etatAvant, etatApres, motif, sourceId, null, null);
    }
  }
}
