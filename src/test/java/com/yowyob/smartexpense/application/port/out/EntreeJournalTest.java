package com.yowyob.smartexpense.application.port.out;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class EntreeJournalTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID ORGANISATION = UUID.randomUUID();
  private static final ContexteUtilisateur CONTEXTE =
      new ContexteUtilisateur("u-1", TENANT, ORGANISATION, null, Set.of());

  @Test
  void redigerLActionDUnUtilisateur() {
    UUID depense = UUID.randomUUID();

    EntreeJournal entree = EntreeJournal.par(CONTEXTE)
        .action("depense.rejetee")
        .objet("depense", depense)
        .etats("SOUMISE", "REJETEE")
        .motif("Justificatif illisible")
        .construire();

    assertThat(entree.tenantId()).isEqualTo(TENANT);
    assertThat(entree.organisationId()).isEqualTo(ORGANISATION);
    assertThat(entree.auteur()).isEqualTo("u-1");
    assertThat(entree.objetId()).isEqualTo(depense.toString());
    assertThat(entree.etatAvant()).isEqualTo("SOUMISE");
    assertThat(entree.etatApres()).isEqualTo("REJETEE");
    assertThat(entree.motif()).isEqualTo("Justificatif illisible");
    assertThat(entree.id()).isNull();
    assertThat(entree.horodatage()).isNull();
  }

  @Test
  void redigerLActionDUnService() {
    EntreeJournal entree = EntreeJournal.parService("eshop", TENANT, ORGANISATION)
        .action("depense.creee")
        .objet("depense", "d-1")
        .source("commande-eshop-77")
        .construire();

    assertThat(entree.auteur()).isEqualTo("service:eshop");
    assertThat(entree.sourceId()).isEqualTo("commande-eshop-77");
  }

  @Test
  void completerALEnregistrement() {
    EntreeJournal entree = EntreeJournal.par(CONTEXTE).action("budget.modifie").objet("budget", "b-1").construire();
    UUID id = UUID.randomUUID();
    Instant moment = Instant.now();

    EntreeJournal complete = entree.enregistree(id, "corr-1", moment);

    assertThat(complete.id()).isEqualTo(id);
    assertThat(complete.correlationId()).isEqualTo("corr-1");
    assertThat(complete.horodatage()).isEqualTo(moment);
    assertThat(complete.action()).isEqualTo("budget.modifie");
  }

  @Test
  void exigerActionEtObjet() {
    assertThatThrownBy(() -> EntreeJournal.par(CONTEXTE).objet("depense", "d-1").construire())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("action");
    assertThatThrownBy(() -> EntreeJournal.par(CONTEXTE).action("depense.validee").construire())
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("objetType");
    assertThatThrownBy(() -> EntreeJournal.parService(" ", TENANT, ORGANISATION))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void filtreRefuseLesValeursHorsLimites() {
    assertThat(new FiltreJournal(" ", null, 0, 50).objetType()).isNull();
    assertThatThrownBy(() -> new FiltreJournal(null, "d-1", 0, 50))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new FiltreJournal(null, null, -1, 50))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new FiltreJournal(null, null, 0, 201))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new FiltreJournal(null, null, 0, 0))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
