package com.yowyob.smartexpense.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import com.yowyob.smartexpense.adapter.in.web.ApiExceptionHandler;
import com.yowyob.smartexpense.adapter.in.web.securite.ContexteUtilisateurResolver;
import com.yowyob.smartexpense.adapter.in.web.securite.MoiController;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.WebFilterChainProxy;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Le décodeur de l'application face à un faux Kernel local qui publie ses clés comme le vrai
 * ({@code /.well-known/jwks.json}, une clé RS256 {@code kernel-core-key-1}).
 */
class DecodeurDeJetonTest {

  private static final String CLE = "kernel-core-key-1";
  private static final Duration DELAI = Duration.ofSeconds(10);

  private RSAKey cleDuKernel;
  private HttpServer kernel;

  @BeforeEach
  void demarrerLeFauxKernel() throws Exception {
    cleDuKernel = new RSAKeyGenerator(2048).keyID(CLE).generate();
    byte[] cles = new JWKSet(cleDuKernel.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
    kernel = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    kernel.createContext("/.well-known/jwks.json", echange -> {
      echange.getResponseHeaders().add("Content-Type", "application/json");
      echange.sendResponseHeaders(200, cles.length);
      echange.getResponseBody().write(cles);
      echange.close();
    });
    kernel.start();
  }

  @AfterEach
  void arreterLeFauxKernel() {
    kernel.stop(0);
  }

  private ReactiveJwtDecoder decodeur(String clientIdAttendu) {
    KernelClientProperties proprietes = new KernelClientProperties(
        "http://127.0.0.1:" + kernel.getAddress().getPort() + "/", "smart-expense-essai", "", "");
    ProprietesSecurite securite =
        new ProprietesSecurite(null, "kernel-core", clientIdAttendu, null);
    return new SecurityConfiguration().decodeurDeJeton(securite, proprietes);
  }

  private String jeton(RSAKey cle, JOSEObjectType type, Consumer<JWTClaimsSet.Builder> reglages)
      throws Exception {
    JWTClaimsSet.Builder champs = new JWTClaimsSet.Builder()
        .issuer("kernel-core")
        .subject("u-1")
        .issueTime(Date.from(Instant.now()))
        .expirationTime(Date.from(Instant.now().plusSeconds(900)))
        .claim("tenantId", "11111111-1111-1111-1111-111111111111")
        .claim("organizationId", "22222222-2222-2222-2222-222222222222")
        .claim("clientId", "smart-expense-1a79fcc5");
    reglages.accept(champs);
    JWSHeader.Builder entete = new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(CLE);
    if (type != null) {
      entete.type(type);
    }
    SignedJWT jwt = new SignedJWT(entete.build(), champs.build());
    jwt.sign(new RSASSASigner(cle));
    return jwt.serialize();
  }

  private String jeton(Consumer<JWTClaimsSet.Builder> reglages) throws Exception {
    return jeton(cleDuKernel, JOSEObjectType.JWT, reglages);
  }

  @Test
  void accepterUnJetonSigneParLeKernel() throws Exception {
    Jwt jwt = decodeur(null).decode(jeton(champs -> { })).block(DELAI);

    assertThat(jwt).isNotNull();
    assertThat(jwt.getSubject()).isEqualTo("u-1");
    assertThat(jwt.getClaimAsString("organizationId"))
        .isEqualTo("22222222-2222-2222-2222-222222222222");
  }

  @Test
  void accepterLesTypesJwtEtAtJwtOuSansType() throws Exception {
    ReactiveJwtDecoder decodeur = decodeur(null);

    assertThat(decodeur.decode(jeton(cleDuKernel, new JOSEObjectType("at+jwt"), c -> { }))
        .block(DELAI)).isNotNull();
    assertThat(decodeur.decode(jeton(cleDuKernel, null, c -> { })).block(DELAI)).isNotNull();
  }

  @Test
  void refuserUnAutreTypeDeJeton() throws Exception {
    String jeton = jeton(cleDuKernel, new JOSEObjectType("secevent+jwt"), c -> { });

    assertThatThrownBy(() -> decodeur(null).decode(jeton).block(DELAI))
        .isInstanceOf(BadJwtException.class);
  }

  @Test
  void refuserUneSignatureDUneAutreCle() throws Exception {
    RSAKey intrus = new RSAKeyGenerator(2048).keyID(CLE).generate();
    String jeton = jeton(intrus, JOSEObjectType.JWT, c -> { });

    assertThatThrownBy(() -> decodeur(null).decode(jeton).block(DELAI))
        .isInstanceOf(BadJwtException.class);
  }

  @Test
  void refuserUnAutreEmetteur() throws Exception {
    String jeton = jeton(champs -> champs.issuer("https://ailleurs.example"));

    assertThatThrownBy(() -> decodeur(null).decode(jeton).block(DELAI))
        .isInstanceOf(BadJwtException.class)
        .hasMessageContaining("iss");
  }

  @Test
  void refuserUnJetonExpire() throws Exception {
    String jeton = jeton(champs -> champs
        .issueTime(Date.from(Instant.now().minusSeconds(3600)))
        .expirationTime(Date.from(Instant.now().minusSeconds(600))));

    assertThatThrownBy(() -> decodeur(null).decode(jeton).block(DELAI))
        .isInstanceOf(BadJwtException.class)
        .hasMessageContaining("expired");
  }

  @Test
  void verifierLApplicationDestinataireQuandElleEstDemandee() throws Exception {
    String pourNous = jeton(champs -> { });
    String pourUneAutre = jeton(champs -> champs.claim("clientId", "eshop-1234"));

    assertThat(decodeur("smart-expense-1a79fcc5").decode(pourNous).block(DELAI)).isNotNull();
    assertThatThrownBy(() -> decodeur("smart-expense-1a79fcc5").decode(pourUneAutre).block(DELAI))
        .isInstanceOf(BadJwtException.class);
    assertThat(decodeur(null).decode(pourUneAutre).block(DELAI)).isNotNull();
  }

  @Test
  void kernelInjoignableNEstPasUnJetonRefuse() throws Exception {
    String jeton = jeton(champs -> { });
    ReactiveJwtDecoder decodeur = decodeur(null);
    kernel.stop(0);

    // Erreur technique et non BadJwtException : la chaîne répond 503, pas 401.
    assertThatThrownBy(() -> decodeur.decode(jeton).block(DELAI))
        .isInstanceOf(JwtException.class)
        .isNotInstanceOf(BadJwtException.class);
  }

  @Test
  void panneDuKernelRepondre503DeBoutEnBout() throws Exception {
    String jeton = jeton(champs -> { });
    ReactiveJwtDecoder decodeur = decodeur(null);
    kernel.stop(0);
    WebTestClient client = WebTestClient.bindToController(new MoiController())
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(r -> r.addCustomResolver(new ContexteUtilisateurResolver()))
        .webFilter(new WebFilterChainProxy(
            SecurityConfiguration.chaine(ServerHttpSecurity.http(), decodeur, null)))
        .configureClient()
        .build();

    client.get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth(jeton))
        .exchange()
        .expectStatus().isEqualTo(HttpStatus.SERVICE_UNAVAILABLE)
        .expectBody()
        .jsonPath("$.success").isEqualTo(false)
        .jsonPath("$.status").isEqualTo(503);
  }

  @Test
  void jetonSigneParLeKernelOuvreLApi() throws Exception {
    String jeton = jeton(champs -> champs.claim("permissions", List.of("smartexpense.depense.lire")));
    WebTestClient client = WebTestClient.bindToController(new MoiController())
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(r -> r.addCustomResolver(new ContexteUtilisateurResolver()))
        .webFilter(new WebFilterChainProxy(
            SecurityConfiguration.chaine(ServerHttpSecurity.http(), decodeur(null), null)))
        .configureClient()
        .build();

    client.get().uri("/api/moi")
        .headers(entetes -> entetes.setBearerAuth(jeton))
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.utilisateurId").isEqualTo("u-1")
        .jsonPath("$.permissions[0]").isEqualTo("smartexpense.depense.lire");
  }

  @Test
  void adresseDesClesDeduiteDuKernelVise() {
    ProprietesSecurite parDefaut = new ProprietesSecurite(null, "kernel-core", null, null);
    KernelClientProperties dev = new KernelClientProperties(
        "https://kernel-core-dev.yowyob.com/", "id", "", "");

    assertThat(SecurityConfiguration.adresseDesCles(parDefaut, dev))
        .isEqualTo("https://kernel-core-dev.yowyob.com/.well-known/jwks.json");
    assertThat(SecurityConfiguration.adresseDesCles(
        new ProprietesSecurite("https://cles.example/jwks", "kernel-core", null, null), dev))
        .isEqualTo("https://cles.example/jwks");
    assertThatThrownBy(() -> SecurityConfiguration.adresseDesCles(
        parDefaut, new KernelClientProperties(" ", "id", "", "")))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("KERNEL_BASE_URL");
  }
}
