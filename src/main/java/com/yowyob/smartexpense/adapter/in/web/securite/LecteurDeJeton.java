package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.util.StringUtils;

/**
 * Tire le {@link ContexteUtilisateur} d'un jeton déjà vérifié (K3, P1).
 *
 * <p>Noms des champs : ceux de la configuration OpenID du Kernel ({@code tenantId},
 * {@code organizationId}, {@code agencyId}, {@code permissions}). Le guide SSO nomme l'agence
 * {@code aid} et le cahier SSO l'organisation {@code oid} : ces formes courtes sont lues aussi,
 * tant qu'un vrai jeton n'a pas tranché. {@code GET /api/moi} montre ce que le backend en tire.
 */
public final class LecteurDeJeton {

  static final List<String> CHAMPS_TENANT = List.of("tenantId", "tid");
  static final List<String> CHAMPS_ORGANISATION = List.of("organizationId", "oid");
  static final List<String> CHAMPS_AGENCE = List.of("agencyId", "aid");
  static final String CHAMP_PERMISSIONS = "permissions";

  private LecteurDeJeton() {
  }

  /**
   * Le contexte du jeton.
   *
   * @throws JetonIncompletException s'il manque l'utilisateur, le tenant ou l'organisation, ou si
   *     l'un d'eux est illisible
   */
  public static ContexteUtilisateur lire(Jwt jwt) {
    List<String> problemes = new ArrayList<>();
    String utilisateur = jwt.getSubject();
    if (!StringUtils.hasText(utilisateur)) {
      problemes.add("sub");
    }
    UUID tenant = identifiant(jwt, CHAMPS_TENANT, true, problemes);
    UUID organisation = identifiant(jwt, CHAMPS_ORGANISATION, true, problemes);
    UUID agence = identifiant(jwt, CHAMPS_AGENCE, false, problemes);
    if (!problemes.isEmpty()) {
      throw new JetonIncompletException(problemes, jwt.getClaims().keySet());
    }
    return new ContexteUtilisateur(utilisateur, tenant, organisation, agence, permissions(jwt));
  }

  /**
   * L'authentification que Spring Security garde pour la requête : le jeton, et ses permissions
   * comme autorités ({@code hasAuthority("smartexpense.depense.lire")}).
   */
  public static JwtAuthenticationToken authentification(Jwt jwt) {
    List<SimpleGrantedAuthority> autorites = permissions(jwt).stream()
        .sorted()
        .map(SimpleGrantedAuthority::new)
        .toList();
    return new JwtAuthenticationToken(jwt, autorites, jwt.getSubject());
  }

  /**
   * Les permissions du jeton : une liste, ou une chaîne séparée par des espaces ou des virgules.
   */
  public static Set<String> permissions(Jwt jwt) {
    Object valeur = jwt.getClaims().get(CHAMP_PERMISSIONS);
    if (valeur instanceof Collection<?> liste) {
      return liste.stream()
          .filter(Objects::nonNull)
          .map(element -> element.toString().trim())
          .filter(code -> !code.isEmpty())
          .collect(Collectors.toUnmodifiableSet());
    }
    if (valeur instanceof String texte) {
      return Arrays.stream(texte.split("[\\s,]+"))
          .filter(code -> !code.isEmpty())
          .collect(Collectors.toUnmodifiableSet());
    }
    return Set.of();
  }

  /** Le premier des champs présent, lu comme un UUID ; un champ obligatoire absent est noté. */
  private static UUID identifiant(
      Jwt jwt, List<String> noms, boolean obligatoire, List<String> problemes) {
    for (String nom : noms) {
      Object valeur = jwt.getClaims().get(nom);
      if (valeur == null || valeur.toString().isBlank()) {
        continue;
      }
      try {
        return UUID.fromString(valeur.toString().trim());
      } catch (IllegalArgumentException illisible) {
        problemes.add(nom + " n'est pas un UUID");
        return null;
      }
    }
    if (obligatoire) {
      problemes.add(noms.getFirst());
    }
    return null;
  }
}
