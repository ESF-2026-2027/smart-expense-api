package com.yowyob.smartexpense.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.adapter.in.web.ApiExceptionHandler;
import com.yowyob.smartexpense.adapter.in.web.SampleItemController;
import com.yowyob.smartexpense.adapter.in.web.securite.ContexteUtilisateurResolver;
import com.yowyob.smartexpense.adapter.in.web.securite.JetonFictifFilter;
import com.yowyob.smartexpense.adapter.in.web.securite.MoiController;
import com.yowyob.smartexpense.application.port.in.ManageSampleItemsUseCase;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.SampleItem;
import java.net.InetSocketAddress;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * La chaîne de sécurité telle que l'application la construit, devant de vrais contrôleurs. Seul
 * le décodeur est remplacé : la vérification de la signature est testée par
 * {@link DecodeurDeJetonTest}.
 */
class SecurityConfigurationTest {

  private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID ORGANISATION = UUID.fromString("22222222-2222-2222-2222-222222222222");

  /** Jetons d'essai : le nom dit ce que le décodeur en fait. */
  private static final ReactiveJwtDecoder DECODEUR = jeton -> switch (jeton) {
    case "valable" -> Mono.just(jwt(true));
    case "sans-organisation" -> Mono.just(jwt(false));
    case "kernel-injoignable" ->
        Mono.error(new JwtException("Couldn't retrieve remote JWK set: Connection refused"));
    default -> Mono.error(new BadJwtException("Signed JWT rejected: Invalid signature"));
  };

  private final ManageSampleItemsUseCase useCase = mock(ManageSampleItemsUseCase.class);

  private static Jwt jwt(boolean avecOrganisation) {
    Jwt.Builder jwt = Jwt.withTokenValue("valable")
        .header("alg", "RS256")
        .issuer("kernel-core")
        .subject("u-1")
        .issuedAt(Instant.now())
        .expiresAt(Instant.now().plusSeconds(900))
        .claim("tenantId", TENANT.toString())
        .claim("permissions", List.of("smartexpense.depense.saisir", "smartexpense.depense.lire"));
    if (avecOrganisation) {
      jwt.claim("organizationId", ORGANISATION.toString());
    }
    return jwt.build();
  }

  private WebTestClient client(JetonFictifFilter jetonFictif, InetSocketAddress adresseDuClient) {
    WebFilterChainProxy securite = new WebFilterChainProxy(
        SecurityConfiguration.chaine(ServerHttpSecurity.http(), DECODEUR, jetonFictif));
    return WebTestClient.bindToController(new MoiController(), new SampleItemController(useCase))
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(resolveurs -> resolveurs.addCustomResolver(new ContexteUtilisateurResolver()))
        // Le client d'essai n'a pas d'adresse : on lui en donne une, avant la sécurité.
        .webFilter((exchange, chain) -> chain.filter(adresseDuClient == null ? exchange
            : exchange.mutate().request(r -> r.remoteAddress(adresseDuClient)).build()))
        .webFilter(securite)
        .configureClient()
        .build();
  }

  private WebTestClient client() {
    return client(null, null);
  }

  @Test
  void sansJetonRepondre401AvecLeCorpsCommun() {
    client().get().uri("/api/moi")
        .exchange()
        .expectStatus().isUnauthorized()
        .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
        .expectBody()
        .jsonPath("$.success").isEqualTo(false)
        .jsonPath("$.status").isEqualTo(401)
        .jsonPath("$.message").isEqualTo("Un jeton d'accès est requis (en-tête Authorization: Bearer).");
  }

  @Test
  void jetonRefuseRepondre401InvalidToken() {
    client().get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth("signature-fausse"))
        .exchange()
        .expectStatus().isUnauthorized()
        .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"")
        .expectBody()
        .jsonPath("$.message").isEqualTo("Le jeton est invalide ou expiré.");
  }

  @Test
  void clesDuKernelIllisiblesRepondre503() {
    client().get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth("kernel-injoignable"))
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
        .expectBody()
        .jsonPath("$.status").isEqualTo(503);
  }

  @Test
  void jetonValableDonneLeContexte() {
    client().get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth("valable"))
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.utilisateurId").isEqualTo("u-1")
        .jsonPath("$.tenantId").isEqualTo(TENANT.toString())
        .jsonPath("$.organisationId").isEqualTo(ORGANISATION.toString())
        .jsonPath("$.permissions[0]").isEqualTo("smartexpense.depense.lire")
        .jsonPath("$.permissions[1]").isEqualTo("smartexpense.depense.saisir");
  }

  @Test
  void jetonSansOrganisationRepondre403AvecLesChampsDuJeton() {
    client().get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth("sans-organisation"))
        .exchange()
        .expectStatus().isForbidden()
        .expectBody()
        .jsonPath("$.details.manquants").isEqualTo("organizationId")
        .jsonPath("$.details.champsDuJeton").isEqualTo("exp, iat, iss, permissions, sub, tenantId");
  }

  @Test
  void ecritureAvecJetonSansJetonCsrf() {
    when(useCase.create(any())).thenReturn(Mono.just(SampleItem.create(TENANT, "Premier")));

    client().post().uri("/api/sample-items")
        .headers(entetes -> entetes.setBearerAuth("valable"))
        .bodyValue(new SampleItemController.CreateRequest("Premier"))
        .exchange()
        .expectStatus().isCreated();
  }

  @Test
  void sondesEtDocumentationRestentOuvertes() {
    // Aucun contrôleur ne les sert dans ce test : 404 prouve que la sécurité les a laissées passer.
    for (String chemin : List.of("/actuator/health", "/actuator/health/readiness",
        "/v3/api-docs", "/swagger-ui/index.html")) {
      client().get().uri(chemin).exchange().expectStatus().isNotFound();
    }
  }

  @Test
  void autresCheminsFermesSansJeton() {
    for (String chemin : List.of("/actuator/metrics", "/", "/api/inconnu")) {
      client().get().uri(chemin).exchange().expectStatus().isUnauthorized();
    }
  }

  @Test
  void jetonFictifPourUneRequeteLocaleSansJeton() {
    ContexteUtilisateur fictif = SecurityConfiguration.utilisateurFictif(
        new ProprietesSecurite.JetonFictif("dev", TENANT, ORGANISATION, null, null));
    JetonFictifFilter filtre = new JetonFictifFilter(fictif);

    client(filtre, new InetSocketAddress("127.0.0.1", 50000)).get().uri("/api/moi")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.utilisateurId").isEqualTo("dev")
        .jsonPath("$.permissions.length()").isEqualTo(Permission.values().length);

    client(filtre, new InetSocketAddress("10.0.0.7", 50000)).get().uri("/api/moi")
        .exchange()
        .expectStatus().isUnauthorized();

    client(filtre, new InetSocketAddress("127.0.0.1", 50000)).get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth("signature-fausse"))
        .exchange()
        .expectStatus().isUnauthorized();
  }

  @Test
  void utilisateurFictifGardeLesPermissionsPrecisees() {
    ContexteUtilisateur fictif = SecurityConfiguration.utilisateurFictif(
        new ProprietesSecurite.JetonFictif("dev", TENANT, ORGANISATION, null,
            Set.of("smartexpense.depense.saisir")));

    assertThat(fictif.permissions()).containsExactly("smartexpense.depense.saisir");
  }
}
