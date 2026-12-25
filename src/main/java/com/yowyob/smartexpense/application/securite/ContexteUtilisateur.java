package com.yowyob.smartexpense.application.securite;

import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Qui agit, et pour quelle organisation (K3, P1).
 *
 * <p>Le contexte est tiré du jeton vérifié, puis passé à chaque cas d'utilisation. Aucun
 * contrôleur ne lit le tenant ou l'organisation dans un en-tête ou un paramètre.
 *
 * <p>Les champs suivent la configuration OpenID du Kernel : {@code sub}, {@code tenantId},
 * {@code organizationId}, {@code agencyId} et {@code permissions}. P1 les confirme sur un vrai
 * jeton, avec {@code GET /api/moi}.
 *
 * <p>Un cas d'utilisation commence par {@link #exiger(Permission)}, puis ne lit et n'écrit que
 * les données de {@link #tenantId()} et {@link #organisationId()}.
 *
 * @param utilisateurId l'utilisateur, champ {@code sub} du jeton
 * @param tenantId le tenant de l'utilisateur
 * @param organisationId l'organisation au nom de laquelle il agit
 * @param agenceId l'agence, ou {@code null} s'il n'agit pas au nom d'une agence
 * @param permissions les permissions que le Kernel lui accorde
 */
public record ContexteUtilisateur(
    String utilisateurId,
    UUID tenantId,
    UUID organisationId,
    UUID agenceId,
    Set<String> permissions) {

  public ContexteUtilisateur {
    if (utilisateurId == null || utilisateurId.isBlank()) {
      throw new IllegalArgumentException("utilisateurId est obligatoire");
    }
    Objects.requireNonNull(tenantId, "tenantId est obligatoire");
    Objects.requireNonNull(organisationId, "organisationId est obligatoire");
    permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
  }

  /** Indique si le jeton accorde cette permission, donnée par son code. */
  public boolean possede(String permission) {
    return permission != null && permissions.contains(permission);
  }

  /** Indique si le jeton accorde cette permission. */
  public boolean possede(Permission permission) {
    return permission != null && permissions.contains(permission.code());
  }

  /**
   * Refuse l'action si le jeton n'accorde pas la permission.
   *
   * @throws AccesRefuseException traduite en 403 par l'API
   */
  public void exiger(Permission permission) {
    if (!possede(permission)) {
      throw new AccesRefuseException(permission);
    }
  }
}
