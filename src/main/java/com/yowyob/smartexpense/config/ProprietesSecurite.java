package com.yowyob.smartexpense.config;

import java.util.Set;
import java.util.UUID;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Réglages de la vérification des jetons (K3, P1), préfixe {@code smartexpense.securite}.
 *
 * <p>Les valeurs par défaut conviennent au Kernel de dev comme à celui de prod : seule
 * {@code KERNEL_BASE_URL} change d'un environnement à l'autre.
 *
 * @param jwksUri adresse des clés publiques du Kernel ; vide : {@code {KERNEL_BASE_URL}/.well-known/jwks.json}
 * @param emetteur valeur attendue du champ {@code iss} des jetons
 * @param clientIdAttendu valeur attendue du champ {@code clientId} ; vide : pas de vérification,
 *     à activer quand un vrai jeton aura confirmé le nom du champ
 * @param jetonFictif utilisateur prêté aux requêtes locales sans jeton, en profil {@code jeton-fictif}
 */
@ConfigurationProperties(prefix = "smartexpense.securite")
public record ProprietesSecurite(
    String jwksUri,
    @DefaultValue("kernel-core") String emetteur,
    String clientIdAttendu,
    @DefaultValue JetonFictif jetonFictif) {

  /**
   * L'utilisateur du profil {@code jeton-fictif}.
   *
   * @param utilisateurId le champ {@code sub}
   * @param tenantId le tenant, celui de {@code KERNEL_TENANT_ID} par défaut
   * @param organisationId une organisation d'essai
   * @param agenceId l'agence, aucune par défaut
   * @param permissions vide : toutes les permissions de la matrice
   */
  public record JetonFictif(
      @DefaultValue("utilisateur-fictif") String utilisateurId,
      @DefaultValue("11111111-1111-1111-1111-111111111111") UUID tenantId,
      @DefaultValue("22222222-2222-2222-2222-222222222222") UUID organisationId,
      UUID agenceId,
      Set<String> permissions) {
  }
}
