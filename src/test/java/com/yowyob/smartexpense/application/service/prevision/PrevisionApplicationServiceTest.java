package com.yowyob.smartexpense.application.service.prevision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.application.erreur.IntrouvableException;
import com.yowyob.smartexpense.application.port.in.prevision.PrevisionCommande;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import com.yowyob.smartexpense.application.port.out.prevision.PrevisionRepositoryPort;
import com.yowyob.smartexpense.application.securite.AccesRefuseException;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class PrevisionApplicationServiceTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID ORGANISATION = UUID.randomUUID();
  private static final LocalDate DANS_UN_MOIS =
      LocalDate.now(PrevisionApplicationService.FUSEAU).plusMonths(1);
  private static final PrevisionCommande COMMANDE =
      new PrevisionCommande("IT", "Serveur", new BigDecimal("1000"), DANS_UN_MOIS);

  private PrevisionRepositoryPort depot;
  private JournalPort journal;
  private PrevisionApplicationService service;

  private static ContexteUtilisateur avec(Permission... permissions) {
    return new ContexteUtilisateur("awa", TENANT, ORGANISATION, null,
        Arrays.stream(permissions).map(Permission::code).collect(Collectors.toSet()));
  }

  @BeforeEach
  void preparer() {
    depot = mock(PrevisionRepositoryPort.class);
    when(depot.enregistrer(any())).thenAnswer(appel -> Mono.just(appel.getArgument(0)));
    journal = mock(JournalPort.class);
    when(journal.enregistrer(any())).thenAnswer(appel -> Mono.just(appel.getArgument(0)));
    service = new PrevisionApplicationService(depot, journal);
  }

  @Test
  void rattacheLaPrevisionALUtilisateurConnecte() {
    StepVerifier.create(service.creer(avec(Permission.BUDGET_GERER), COMMANDE))
        .assertNext(prevision -> {
          assertThat(prevision.tenantId()).isEqualTo(TENANT);
          assertThat(prevision.organisationId()).isEqualTo(ORGANISATION);
          assertThat(prevision.auteurId()).isEqualTo("awa");
        })
        .verifyComplete();
  }

  @Test
  void sansPermissionRienNAtteintLaBase() {
    ContexteUtilisateur lecteur = avec(Permission.BUDGET_LIRE);

    StepVerifier.create(service.creer(lecteur, COMMANDE)).verifyError(AccesRefuseException.class);
    StepVerifier.create(service.modifier(lecteur, UUID.randomUUID(), COMMANDE))
        .verifyError(AccesRefuseException.class);
    StepVerifier.create(service.annuler(lecteur, UUID.randomUUID()))
        .verifyError(AccesRefuseException.class);
    StepVerifier.create(service.lister(avec(), null, 0, 50))
        .verifyError(AccesRefuseException.class);
    verifyNoInteractions(depot, journal);
  }

  @Test
  void unePrevisionDUneAutreOrganisationEstIntrouvable() {
    UUID id = UUID.randomUUID();
    when(depot.trouver(TENANT, ORGANISATION, id)).thenReturn(Mono.empty());

    StepVerifier.create(service.annuler(avec(Permission.BUDGET_GERER), id))
        .verifyError(IntrouvableException.class);
    verify(depot, never()).enregistrer(any());
    verifyNoInteractions(journal);
  }

  @Test
  void realiserRelieLaDepense() {
    Prevision prevision = Prevision.creer(TENANT, ORGANISATION, "awa", "IT", "Serveur",
        BigDecimal.TEN, DANS_UN_MOIS, DANS_UN_MOIS);
    UUID depense = UUID.randomUUID();
    when(depot.trouver(TENANT, ORGANISATION, prevision.id())).thenReturn(Mono.just(prevision));

    StepVerifier.create(service.realiser(avec(Permission.DEPENSE_SAISIR), prevision.id(), depense))
        .assertNext(resultat -> {
          assertThat(resultat.statut()).isEqualTo(StatutPrevision.REALISEE);
          assertThat(resultat.depenseId()).isEqualTo(depense);
        })
        .verifyComplete();

    EntreeJournal entree = entreeJournalisee();
    assertThat(entree.action()).isEqualTo("prevision.realisee");
    assertThat(entree.sourceId()).isEqualTo(depense.toString());
  }

  @Test
  void laCreationEstJournalisee() {
    Prevision creee = service.creer(avec(Permission.BUDGET_GERER), COMMANDE).block();

    EntreeJournal entree = entreeJournalisee();
    assertThat(entree.action()).isEqualTo("prevision.creee");
    assertThat(entree.objetType()).isEqualTo("prevision");
    assertThat(entree.objetId()).isEqualTo(creee.id().toString());
    assertThat(entree.auteur()).isEqualTo("awa");
    assertThat(entree.organisationId()).isEqualTo(ORGANISATION);
    assertThat(entree.etatAvant()).isNull();
    assertThat(entree.etatApres()).isEqualTo("PREVUE");
  }

  @Test
  void laModificationJournaliseLeContenuAvantEtApres() {
    Prevision prevision = existante();

    service.modifier(avec(Permission.BUDGET_GERER), prevision.id(), COMMANDE).block();

    EntreeJournal entree = entreeJournalisee();
    assertThat(entree.action()).isEqualTo("prevision.modifiee");
    assertThat(entree.etatAvant()).contains("montant=10.00");
    assertThat(entree.etatApres()).contains("montant=1000.00");
  }

  @Test
  void lAnnulationJournaliseLeChangementDEtat() {
    Prevision prevision = existante();

    service.annuler(avec(Permission.BUDGET_GERER), prevision.id()).block();

    EntreeJournal entree = entreeJournalisee();
    assertThat(entree.action()).isEqualTo("prevision.annulee");
    assertThat(entree.etatAvant()).isEqualTo("PREVUE");
    assertThat(entree.etatApres()).isEqualTo("ANNULEE");
  }

  private Prevision existante() {
    Prevision prevision = Prevision.creer(TENANT, ORGANISATION, "awa", "IT", "Serveur",
        BigDecimal.TEN, DANS_UN_MOIS, DANS_UN_MOIS);
    when(depot.trouver(TENANT, ORGANISATION, prevision.id())).thenReturn(Mono.just(prevision));
    return prevision;
  }

  private EntreeJournal entreeJournalisee() {
    ArgumentCaptor<EntreeJournal> entree = ArgumentCaptor.forClass(EntreeJournal.class);
    verify(journal).enregistrer(entree.capture());
    return entree.getValue();
  }
}
