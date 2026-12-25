package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Profil {@code jeton-fictif}, pour le développement seulement : une requête venue de la machine
 * elle-même (127.0.0.1 ou ::1) et sans en-tête {@code Authorization} agit au nom d'un utilisateur
 * fictif (K3, P1).
 *
 * <p>Il sert à essayer l'API avec curl ou Swagger tant que l'équipe n'a pas de compte d'essai sur
 * le Kernel. Un vrai jeton, quand il est fourni, est toujours vérifié. Une requête passée par un
 * proxy (en-têtes {@code X-Forwarded-For}, {@code Forwarded} ou {@code X-Real-IP}) n'en profite
 * jamais. Le jeton fictif n'ouvre rien chez le Kernel : ce profil va avec le profil
 * {@code bouchon}.
 *
 * <p>Ajouté à la chaîne de sécurité par {@code SecurityConfiguration}, jamais déclaré comme bean :
 * Spring l'appliquerait alors aussi en dehors de la chaîne.
 */
public class JetonFictifFilter implements WebFilter {

  static final String VALEUR_DU_JETON = "jeton-fictif";
  private static final List<String> ENTETES_DE_PROXY =
      List.of("X-Forwarded-For", "Forwarded", "X-Real-IP");

  private final JwtAuthenticationToken authentification;

  public JetonFictifFilter(ContexteUtilisateur utilisateur) {
    Jwt.Builder jeton = Jwt.withTokenValue(VALEUR_DU_JETON)
        .header("alg", "none")
        .issuer(VALEUR_DU_JETON)
        .subject(utilisateur.utilisateurId())
        .issuedAt(Instant.now())
        .claim("tenantId", utilisateur.tenantId().toString())
        .claim("organizationId", utilisateur.organisationId().toString())
        .claim(LecteurDeJeton.CHAMP_PERMISSIONS, List.copyOf(utilisateur.permissions()));
    if (utilisateur.agenceId() != null) {
      jeton.claim("agencyId", utilisateur.agenceId().toString());
    }
    this.authentification = LecteurDeJeton.authentification(jeton.build());
  }

  @Override
  public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
    ServerHttpRequest requete = exchange.getRequest();
    if (requete.getHeaders().containsHeader(HttpHeaders.AUTHORIZATION) || !locale(requete)) {
      return chain.filter(exchange);
    }
    return chain.filter(exchange)
        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentification));
  }

  /** Vraie pour une requête de la machine elle-même, qui n'a traversé aucun proxy. */
  static boolean locale(ServerHttpRequest requete) {
    if (ENTETES_DE_PROXY.stream().anyMatch(requete.getHeaders()::containsHeader)) {
      return false;
    }
    InetSocketAddress adresse = requete.getRemoteAddress();
    return adresse != null
        && adresse.getAddress() != null
        && adresse.getAddress().isLoopbackAddress();
  }
}
