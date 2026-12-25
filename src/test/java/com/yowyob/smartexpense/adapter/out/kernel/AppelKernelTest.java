package com.yowyob.smartexpense.adapter.out.kernel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.yowyob.smartexpense.adapter.in.web.CorrelationIdFilter;
import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.util.context.Context;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@link AppelKernel} et le client de {@link KernelWebClientConfiguration}, face au faux Kernel. */
class AppelKernelTest {

  static final UUID TENANT = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
  static final UUID ORGANISATION = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000002");
  static final ContexteUtilisateur CONTEXTE =
      new ContexteUtilisateur("utilisateur-1", TENANT, ORGANISATION, null, Set.of());

  private FauxKernel faux;

  @BeforeEach
  void demarrer() {
    faux = FauxKernel.demarrer();
  }

  @AfterEach
  void arreter() {
    faux.close();
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Objet(String nom, Integer nombre) {
  }

  @Test
  void lireEnvoieLeContexteEtRetireLEnveloppe() {
    faux.repondre("GET", "/api/objets/o-1", 200, """
        {"success":true,"data":{"nom":"essai","nombre":3,"autre":"ignoré"},
         "message":"ok","timestamp":"2026-12-25T10:00:00Z"}""");

    Objet objet = faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1").block();

    assertThat(objet).isEqualTo(new Objet("essai", 3));
    FauxKernel.Requete requete = faux.seuleRequete();
    assertThat(requete.methode()).isEqualTo("GET");
    // Le tenant du contexte remplace celui par défaut, sans s'y ajouter.
    assertThat(requete.valeurs("X-Tenant-Id")).containsExactly(TENANT.toString());
    assertThat(requete.entete("X-Organization-Id")).isEqualTo(ORGANISATION.toString());
    assertThat(requete.entete("X-Client-Id")).isEqualTo(FauxKernel.CLIENT_ID);
    assertThat(requete.entete("X-Api-Key")).isEqualTo(FauxKernel.CLE_API);
    assertThat(requete.entete("Accept")).isEqualTo("application/json");
    assertThat(requete.entete("Authorization")).isNull();
  }

  @Test
  void leJetonEtLaCorrelationDeLaRequeteSontRelayes() {
    faux.repondre("GET", "/api/objets/o-1", 200, "{\"success\":true,\"data\":{\"nom\":\"a\"}}");
    Jwt jeton = Jwt.withTokenValue("jeton-de-l-utilisateur")
        .header("alg", "RS256")
        .subject("utilisateur-1")
        .build();

    faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1")
        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(
            new JwtAuthenticationToken(jeton)))
        .contextWrite(Context.of(CorrelationIdFilter.CLE, "essai-42"))
        .block();

    FauxKernel.Requete requete = faux.seuleRequete();
    assertThat(requete.entete("Authorization")).isEqualTo("Bearer jeton-de-l-utilisateur");
    assertThat(requete.entete("X-Correlation-Id")).isEqualTo("essai-42");
  }

  @Test
  void sansDataLaLectureEstVide() {
    faux.repondre("GET", "/api/objets/o-1", 200, "{\"success\":true}");

    assertThat(faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1").blockOptional())
        .isEmpty();
  }

  @Test
  void lireListeRendLesElementsOuUneListeVide() {
    faux.repondre("GET", "/api/objets", 200,
        "{\"success\":true,\"data\":[{\"nom\":\"a\"},{\"nom\":\"b\",\"nombre\":2}]}");
    faux.repondre("GET", "/api/vides", 200, "{\"success\":true,\"data\":null}");
    AppelKernel appel = faux.appel();

    assertThat(appel.lireListe(CONTEXTE, Objet.class, "/api/objets").block())
        .containsExactly(new Objet("a", null), new Objet("b", 2));
    assertThat(appel.lireListe(CONTEXTE, Objet.class, "/api/vides").block()).isEmpty();
  }

  @Test
  void successFalseDevientUne502() {
    faux.repondre("GET", "/api/objets/o-1", 200,
        "{\"success\":false,\"message\":\"refusé\",\"errorCode\":\"OBJ_INCONNU\"}");

    assertThatThrownBy(() ->
        faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1").block())
        .isInstanceOfSatisfying(KernelApiException.class, erreur -> {
          assertThat(erreur.status()).isEqualTo(502);
          assertThat(erreur.getMessage()).contains("/api/objets/{id}", "OBJ_INCONNU")
              .doesNotContain("o-1");
        });
  }

  @Test
  void leStatutDErreurDuKernelEstGarde() {
    faux.repondre("GET", "/api/objets/o-1", 401, "{\"success\":false}");

    assertThatThrownBy(() ->
        faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1").block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(401));
  }

  @Test
  void uneReponseIllisibleDevientUne502() {
    faux.repondre("GET", "/api/objets/o-1", 200, "<html>pas du JSON</html>");

    assertThatThrownBy(() ->
        faux.appel().lire(CONTEXTE, Objet.class, "/api/objets/{id}", "o-1").block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(502));
  }

  @Test
  void unKernelInjoignableDevientUne503() {
    FauxKernel eteint = FauxKernel.demarrer();
    AppelKernel appel = eteint.appel();
    eteint.close();

    assertThatThrownBy(() -> appel.lire(CONTEXTE, Objet.class, "/api/objets").block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(503));
  }

  @Test
  void unKernelTropLentDevientUne504() {
    faux.repondreApres(Duration.ofSeconds(3), "GET", "/api/objets", 200, "{\"success\":true}");
    AppelKernel appel = new AppelKernel(faux.client(), Duration.ofMillis(300));

    assertThatThrownBy(() -> appel.lire(CONTEXTE, Objet.class, "/api/objets").block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(504));
  }

  @Test
  void envoyerPosteDuJsonSansLireLaReponse() {
    // Réponse sans l'enveloppe, comme celle des notifications.
    faux.repondre("POST", "/api/envois", 201, "{\"id\":\"livraison-1\",\"status\":\"QUEUED\"}");

    faux.appel().envoyer(CONTEXTE, Map.of("nom", "essai"), "/api/envois").block();

    FauxKernel.Requete requete = faux.seuleRequete();
    assertThat(requete.methode()).isEqualTo("POST");
    assertThat(requete.entete("Content-Type")).startsWith("application/json");
    assertThat(requete.valeurs("X-Tenant-Id")).containsExactly(TENANT.toString());
    JsonNode corps = JsonMapper.shared().readTree(requete.texte());
    assertThat(corps.get("nom").asString()).isEqualTo("essai");
  }

  @Test
  void envoyerRefuseGardeLeStatut() {
    faux.repondre("POST", "/api/envois", 400, "{\"message\":\"canal inconnu\"}");

    assertThatThrownBy(() ->
        faux.appel().envoyer(CONTEXTE, Map.of("nom", "essai"), "/api/envois").block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(400));
  }
}
