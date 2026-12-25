package com.yowyob.smartexpense.adapter.out.kernel.bouchon;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.FichierAEnvoyer;
import com.yowyob.smartexpense.application.port.out.kernel.FichierDepose;
import com.yowyob.smartexpense.application.port.out.kernel.Notification;
import com.yowyob.smartexpense.application.port.out.kernel.Notification.Canal;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Les bouchons du profil {@code bouchon} se comportent comme le Kernel, sans lui. */
class BouchonsTest {

  private static final UUID TENANT = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000001");
  private static final ContexteUtilisateur CONTEXTE = new ContexteUtilisateur(
      "utilisateur-1", TENANT, UUID.fromString("bbbbbbbb-0000-0000-0000-000000000002"), null,
      Set.of());
  private static final ContexteUtilisateur AUTRE_ORGANISATION = new ContexteUtilisateur(
      "utilisateur-2", TENANT, UUID.fromString("bbbbbbbb-0000-0000-0000-000000000003"), null,
      Set.of());

  @Test
  void lOrganisationEstCelleDuContexteAvecDeuxAgences() {
    OrganisationBouchon bouchon = new OrganisationBouchon();

    assertThat(bouchon.organisation(CONTEXTE).block().id())
        .isEqualTo(CONTEXTE.organisationId());
    List<Agence> agences = bouchon.agences(CONTEXTE).collectList().block();
    assertThat(agences).extracting(Agence::id)
        .containsExactly(OrganisationBouchon.SIEGE, OrganisationBouchon.AGENCE);
    assertThat(agences).filteredOn(Agence::siege).hasSize(1);
  }

  @Test
  void lesNotificationsSontGardeesSansEtreEnvoyees() {
    NotificationBouchon bouchon = new NotificationBouchon();
    for (int numero = 1; numero <= NotificationBouchon.GARDEES + 5; numero++) {
      bouchon.notifier(CONTEXTE,
          new Notification("utilisateur-1", Canal.IN_APP, "Sujet " + numero, "Texte")).block();
    }

    assertThat(bouchon.envoyees()).hasSize(NotificationBouchon.GARDEES);
    assertThat(bouchon.envoyees().get(0).sujet()).isEqualTo("Sujet 6");
    bouchon.oublier();
    assertThat(bouchon.envoyees()).isEmpty();
  }

  @Test
  void unFichierDeposeARenvoieUnLienDansSonOrganisationSeulement() {
    FichierBouchon bouchon = new FichierBouchon();
    FichierDepose depose = bouchon.deposer(CONTEXTE, new FichierAEnvoyer(
        "recu.pdf", "application/pdf", "%PDF".getBytes(StandardCharsets.UTF_8))).block();

    assertThat(depose.taille()).isEqualTo(4);
    assertThat(bouchon.lienTemporaire(CONTEXTE, depose.id()).block())
        .isEqualTo(FichierBouchon.ADRESSE + depose.id());
    assertThatThrownBy(() -> bouchon.lienTemporaire(AUTRE_ORGANISATION, depose.id()).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(404));
    assertThatThrownBy(() -> bouchon.lienTemporaire(CONTEXTE, UUID.randomUUID()).block())
        .isInstanceOf(KernelApiException.class);
  }
}
