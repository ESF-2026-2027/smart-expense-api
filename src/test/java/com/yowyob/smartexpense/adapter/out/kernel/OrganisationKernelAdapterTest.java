package com.yowyob.smartexpense.adapter.out.kernel;

import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.CONTEXTE;
import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.ORGANISATION;
import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.TENANT;
import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link OrganisationKernelAdapter} sur les réponses du Swagger du Kernel. */
class OrganisationKernelAdapterTest {

  private static final String CHEMIN = "/api/organizations/" + ORGANISATION;
  private static final UUID SIEGE = UUID.fromString("cccccccc-0000-0000-0000-000000000001");
  private static final UUID AGENCE = UUID.fromString("cccccccc-0000-0000-0000-000000000002");

  private FauxKernel faux;
  private OrganisationKernelAdapter adaptateur;

  @BeforeEach
  void demarrer() {
    faux = FauxKernel.demarrer();
    adaptateur = new OrganisationKernelAdapter(faux.appel(), CacheKernel.sansCache());
  }

  @AfterEach
  void arreter() {
    faux.close();
  }

  @Test
  void organisationLueAvecSonNomAffiche() {
    faux.repondre("GET", CHEMIN, 200, """
        {"success":true,"data":{"id":"%s","tenantId":"%s","code":"ACME","shortName":"Acme",
         "longName":"Acme SARL","displayName":"Acme Cameroun","legalName":"Acme SARL",
         "isActive":true,"status":"ACTIVE","createdAt":"2026-01-01T00:00:00Z"}}"""
        .formatted(ORGANISATION, TENANT));

    Organisation organisation = adaptateur.organisation(CONTEXTE).block();

    assertThat(organisation).isEqualTo(
        new Organisation(ORGANISATION, "ACME", "Acme Cameroun", true));
    assertThat(faux.seuleRequete().valeurs("X-Organization-Id"))
        .containsExactly(ORGANISATION.toString());
  }

  @Test
  void sansNomAfficheLeNomLongEtSansIsActiveInactive() {
    faux.repondre("GET", CHEMIN, 200, """
        {"success":true,"data":{"id":"%s","code":"ACME","displayName":" ",
         "longName":"Acme SARL"}}""".formatted(ORGANISATION));

    assertThat(adaptateur.organisation(CONTEXTE).block())
        .isEqualTo(new Organisation(ORGANISATION, "ACME", "Acme SARL", false));
  }

  @Test
  void agencesLuesAvecLeSiege() {
    faux.repondre("GET", CHEMIN + "/agencies", 200, """
        {"success":true,"data":[
          {"id":"%s","code":"SIEGE","name":"Siège","active":true,"isHeadquarter":true},
          {"id":"%s","code":"DLA","shortName":"Douala","active":false,"isHeadquarter":false}
        ]}""".formatted(SIEGE, AGENCE));

    assertThat(adaptateur.agences(CONTEXTE).collectList().block()).containsExactly(
        new Agence(SIEGE, "SIEGE", "Siège", true, true),
        new Agence(AGENCE, "DLA", "Douala", false, false));
  }

  @Test
  void sansAgencesLaListeEstVide() {
    faux.repondre("GET", CHEMIN + "/agencies", 200, "{\"success\":true,\"data\":[]}");

    assertThat(adaptateur.agences(CONTEXTE).collectList().block()).isEmpty();
  }

  @Test
  void leNomDeRepliEstLeCode() {
    assertThat(OrganisationKernelAdapter.premierNom(null, "", "  ", "CODE")).isEqualTo("CODE");
    assertThat(OrganisationKernelAdapter.premierNom(null, null)).isEmpty();
  }
}
