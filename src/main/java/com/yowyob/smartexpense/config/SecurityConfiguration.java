package com.yowyob.smartexpense.config;

import com.yowyob.smartexpense.adapter.in.web.securite.JetonFictifFilter;
import com.yowyob.smartexpense.adapter.in.web.securite.LecteurDeJeton;
import com.yowyob.smartexpense.adapter.in.web.securite.ReponsesSecurite;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTypeValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;
import org.springframework.security.web.server.savedrequest.NoOpServerRequestCache;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Mono;

/**
 * Sécurité de l'API (K3, P1) : chaque requête porte le jeton d'un utilisateur, signé par le
 * Kernel.
 *
 * <ul>
 *   <li>La signature est vérifiée avec les clés publiques du Kernel
 *       ({@code {KERNEL_BASE_URL}/.well-known/jwks.json}, RS256). L'émetteur doit être
 *       {@code kernel-core}, une valeur qui n'est pas une URL : la découverte par
 *       {@code issuer-uri} échouerait. Le jeton ne doit pas avoir expiré.
 *   <li>Sans jeton valable : 401. Jeton valable sans organisation choisie, ou sans la permission
 *       qu'exige l'action : 403. Clés du Kernel illisibles : 503.
 *   <li>Restent ouverts : les sondes de santé (Docker, Traefik) et la documentation de l'API.
 *   <li>Pas de session ni de cookie : chaque requête est jugée sur son jeton, d'où l'absence de
 *       protection CSRF, inutile sans cookie.
 * </ul>
 *
 * <p>Profil {@code jeton-fictif} : voir {@link JetonFictifFilter}.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
public class SecurityConfiguration {

  /** Profil de développement : une requête locale sans jeton agit au nom d'un utilisateur fictif. */
  public static final String PROFIL_JETON_FICTIF = "jeton-fictif";

  /** Au-delà, la vérification d'un jeton abandonne (503) : un Kernel figé ne bloque pas l'API. */
  static final Duration DELAI_DE_VERIFICATION = Duration.ofSeconds(5);

  /** Formes de l'en-tête {@code typ} acceptées : celle d'un JWT, et celle d'un jeton d'accès. */
  static final List<String> TYPES_DE_JETON = List.of("JWT", "at+jwt");

  static final String[] CHEMINS_OUVERTS = {
    "/actuator/health", "/actuator/health/**", "/actuator/info",
    "/v3/api-docs", "/v3/api-docs/**", "/swagger-ui.html", "/swagger-ui/**", "/webjars/**"
  };

  private static final Logger LOGGER = LoggerFactory.getLogger(SecurityConfiguration.class);

  @Bean
  SecurityWebFilterChain chaineDeSecurite(
      ServerHttpSecurity http,
      ReactiveJwtDecoder decodeurDeJeton,
      ProprietesSecurite securite,
      Environment environnement) {
    JetonFictifFilter jetonFictif = null;
    if (environnement.acceptsProfiles(Profiles.of(PROFIL_JETON_FICTIF))) {
      ContexteUtilisateur fictif = utilisateurFictif(securite.jetonFictif());
      jetonFictif = new JetonFictifFilter(fictif);
      LOGGER.warn("Profil {} actif : toute requête locale sans jeton agit au nom de {} "
              + "(organisation {}, {} permissions). Ne jamais l'activer en production.",
          PROFIL_JETON_FICTIF, fictif.utilisateurId(), fictif.organisationId(),
          fictif.permissions().size());
    }
    if (!StringUtils.hasText(securite.clientIdAttendu())) {
      LOGGER.info("Le champ clientId des jetons n'est pas vérifié "
          + "(smartexpense.securite.client-id-attendu vide).");
    }
    return chaine(http, decodeurDeJeton, jetonFictif);
  }

  /** La chaîne elle-même ; les tests la construisent avec un décodeur d'essai. */
  static SecurityWebFilterChain chaine(
      ServerHttpSecurity http, ReactiveJwtDecoder decodeur, JetonFictifFilter jetonFictif) {
    ReponsesSecurite reponses = new ReponsesSecurite();
    http
        .csrf(ServerHttpSecurity.CsrfSpec::disable)
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .logout(ServerHttpSecurity.LogoutSpec::disable)
        .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
        .requestCache(cache -> cache.requestCache(NoOpServerRequestCache.getInstance()))
        .authorizeExchange(acces -> acces
            .pathMatchers(CHEMINS_OUVERTS).permitAll()
            .anyExchange().authenticated())
        .oauth2ResourceServer(serveur -> serveur
            .jwt(jwt -> jwt
                .jwtDecoder(decodeur)
                .jwtAuthenticationConverter(jeton -> Mono.just(LecteurDeJeton.authentification(jeton))))
            .authenticationEntryPoint(reponses)
            .accessDeniedHandler(reponses)
            .authenticationFailureHandler(reponses))
        .exceptionHandling(erreurs -> erreurs
            .authenticationEntryPoint(reponses)
            .accessDeniedHandler(reponses));
    if (jetonFictif != null) {
      http.addFilterAt(jetonFictif, SecurityWebFiltersOrder.AUTHENTICATION);
    }
    return http.build();
  }

  /**
   * Décodeur des jetons du Kernel.
   *
   * <p>Quand les clés ne peuvent pas être lues, Spring Security 7 lève une
   * {@code IllegalStateException} (« Could not obtain the keys ») qui traverserait la chaîne et
   * donnerait 500. Toute erreur autre qu'un jeton refusé devient donc une {@link JwtException},
   * que la chaîne traduit en 503. Un Kernel qui ne répond plus du tout est abandonné après
   * {@link #DELAI_DE_VERIFICATION}.
   */
  @Bean
  ReactiveJwtDecoder decodeurDeJeton(ProprietesSecurite securite, KernelClientProperties kernel) {
    String adresse = adresseDesCles(securite, kernel);
    LOGGER.info("Jetons vérifiés avec les clés de {}, émetteur attendu : {}",
        adresse, securite.emetteur());
    NimbusReactiveJwtDecoder nimbus = NimbusReactiveJwtDecoder.withJwkSetUri(adresse)
        .jwsAlgorithm(SignatureAlgorithm.RS256)
        .build();
    nimbus.setJwtValidator(validateurs(securite));
    return jeton -> Mono.defer(() -> nimbus.decode(jeton))
        .timeout(DELAI_DE_VERIFICATION)
        .onErrorMap(erreur -> !(erreur instanceof JwtException),
            erreur -> new JwtException(
                "Vérification du jeton impossible : " + erreur.getMessage(), erreur));
  }

  /** {@code smartexpense.securite.jwks-uri}, ou les clés publiées par le Kernel visé. */
  static String adresseDesCles(ProprietesSecurite securite, KernelClientProperties kernel) {
    if (StringUtils.hasText(securite.jwksUri())) {
      return securite.jwksUri();
    }
    if (kernel == null || !StringUtils.hasText(kernel.baseUrl())) {
      throw new IllegalStateException(
          "Adresse du Kernel absente : renseigner KERNEL_BASE_URL (ou smartexpense.securite.jwks-uri).");
    }
    return kernel.baseUrl().replaceAll("/+$", "") + "/.well-known/jwks.json";
  }

  /** Émetteur, dates, type du jeton et, s'il est demandé, application destinataire. */
  static OAuth2TokenValidator<Jwt> validateurs(ProprietesSecurite securite) {
    List<OAuth2TokenValidator<Jwt>> validateurs = new ArrayList<>();
    validateurs.add(new JwtIssuerValidator(securite.emetteur()));
    JwtTypeValidator type = new JwtTypeValidator(TYPES_DE_JETON);
    type.setAllowEmpty(true);
    validateurs.add(type);
    if (StringUtils.hasText(securite.clientIdAttendu())) {
      String attendu = securite.clientIdAttendu();
      validateurs.add(new JwtClaimValidator<>("clientId", attendu::equals));
    }
    // Ajoute la vérification des dates (exp, nbf), avec 60 s de tolérance d'horloge.
    return JwtValidators.createDefaultWithValidators(validateurs);
  }

  /** L'utilisateur du profil jeton-fictif ; sans permissions précisées, il les a toutes. */
  static ContexteUtilisateur utilisateurFictif(ProprietesSecurite.JetonFictif fictif) {
    Set<String> permissions = fictif.permissions() == null || fictif.permissions().isEmpty()
        ? Arrays.stream(Permission.values()).map(Permission::code).collect(Collectors.toSet())
        : fictif.permissions();
    return new ContexteUtilisateur(fictif.utilisateurId(), fictif.tenantId(),
        fictif.organisationId(), fictif.agenceId(), permissions);
  }
}
