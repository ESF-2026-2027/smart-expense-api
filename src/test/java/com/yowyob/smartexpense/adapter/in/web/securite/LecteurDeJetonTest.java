package com.yowyob.smartexpense.adapter.in.web.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class LecteurDeJetonTest {

  private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID ORGANISATION = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final UUID AGENCE = UUID.fromString("33333333-3333-3333-3333-333333333333");

  private static Jwt.Builder jeton() {
    return Jwt.withTokenValue("jeton").header("alg", "RS256").subject("u-1");
  }

  @Test
  void lireLesChampsAnnoncesParLeKernel() {
    Jwt jwt = jeton()
        .claim("tenantId", TENANT.toString())
        .claim("organizationId", ORGANISATION.toString())
        .claim("agencyId", AGENCE.toString())
        .claim("permissions", List.of("smartexpense.depense.lire", "smartexpense.depense.saisir"))
        .build();

    ContexteUtilisateur contexte = LecteurDeJeton.lire(jwt);

    assertThat(contexte.utilisateurId()).isEqualTo("u-1");
    assertThat(contexte.tenantId()).isEqualTo(TENANT);
    assertThat(contexte.organisationId()).isEqualTo(ORGANISATION);
    assertThat(contexte.agenceId()).isEqualTo(AGENCE);
    assertThat(contexte.permissions())
        .containsExactlyInAnyOrder("smartexpense.depense.lire", "smartexpense.depense.saisir");
  }

  @Test
  void lireAussiLesFormesCourtesDuGuideSso() {
    Jwt jwt = jeton()
        .claim("tid", TENANT.toString())
        .claim("oid", ORGANISATION.toString())
        .claim("aid", AGENCE.toString())
        .build();

    ContexteUtilisateur contexte = LecteurDeJeton.lire(jwt);

    assertThat(contexte.tenantId()).isEqualTo(TENANT);
    assertThat(contexte.organisationId()).isEqualTo(ORGANISATION);
    assertThat(contexte.agenceId()).isEqualTo(AGENCE);
    assertThat(contexte.permissions()).isEmpty();
  }

  @Test
  void agenceFacultative() {
    Jwt jwt = jeton()
        .claim("tenantId", TENANT.toString())
        .claim("organizationId", ORGANISATION.toString())
        .build();

    assertThat(LecteurDeJeton.lire(jwt).agenceId()).isNull();
  }

  @Test
  void lirePermissionsEnChaine() {
    Jwt jwt = jeton().claim("permissions", "smartexpense.budget.lire, smartexpense.journal.lire  x").build();

    assertThat(LecteurDeJeton.permissions(jwt))
        .containsExactlyInAnyOrder("smartexpense.budget.lire", "smartexpense.journal.lire", "x");
  }

  @Test
  void sansOrganisationNommerLeChampManquantEtCeuxDuJeton() {
    Jwt jwt = jeton().claim("tenantId", TENANT.toString()).build();

    assertThatThrownBy(() -> LecteurDeJeton.lire(jwt))
        .isInstanceOf(JetonIncompletException.class)
        .hasMessageContaining("organizationId")
        .satisfies(erreur -> {
          JetonIncompletException incomplet = (JetonIncompletException) erreur;
          assertThat(incomplet.details()).containsEntry("manquants", "organizationId");
          assertThat(incomplet.details()).containsEntry("champsDuJeton", "sub, tenantId");
        });
  }

  @Test
  void refuserUnIdentifiantQuiNestPasUnUuid() {
    Jwt jwt = jeton()
        .claim("tenantId", TENANT.toString())
        .claim("organizationId", "org-42")
        .build();

    assertThatThrownBy(() -> LecteurDeJeton.lire(jwt))
        .isInstanceOf(JetonIncompletException.class)
        .hasMessageContaining("organizationId n'est pas un UUID");
  }

  @Test
  void donnerLesPermissionsCommeAutorites() {
    Jwt jwt = jeton().claim("permissions", List.of("smartexpense.depense.valider")).build();

    JwtAuthenticationToken authentification = LecteurDeJeton.authentification(jwt);

    assertThat(authentification.getName()).isEqualTo("u-1");
    assertThat(authentification.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("smartexpense.depense.valider");
    assertThat(authentification.isAuthenticated()).isTrue();
  }
}
