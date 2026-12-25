package com.yowyob.smartexpense.adapter.out.kernel;

import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.CONTEXTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.Notification;
import com.yowyob.smartexpense.application.port.out.kernel.Notification.Canal;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@link NotificationKernelAdapter} : la {@code SendNotificationRequest} envoyée au Kernel. */
class NotificationKernelAdapterTest {

  private static final String DESTINATAIRE = UUID.randomUUID().toString();
  private static final String LIVRAISON = """
      {"id":"%s","channel":"IN_APP","status":"QUEUED"}""".formatted(UUID.randomUUID());

  private FauxKernel faux;
  private NotificationKernelAdapter adaptateur;

  @BeforeEach
  void demarrer() {
    faux = FauxKernel.demarrer();
    adaptateur = new NotificationKernelAdapter(faux.appel());
  }

  @AfterEach
  void arreter() {
    faux.close();
  }

  @Test
  void notifierPosteLaDemandeAttendue() {
    faux.repondre("POST", NotificationKernelAdapter.LIVRAISONS, 201, LIVRAISON);

    adaptateur.notifier(CONTEXTE, new Notification(DESTINATAIRE, Canal.IN_APP,
        "Dépense rejetée", "Votre dépense du 24/12 a été rejetée.")).block();

    JsonNode corps = JsonMapper.shared().readTree(faux.seuleRequete().texte());
    assertThat(corps.get("recipientUserId").asString()).isEqualTo(DESTINATAIRE);
    assertThat(corps.get("channel").asString()).isEqualTo("IN_APP");
    assertThat(corps.get("subject").asString()).isEqualTo("Dépense rejetée");
    assertThat(corps.get("body").asString()).isEqualTo("Votre dépense du 24/12 a été rejetée.");
  }

  @Test
  void unSujetAbsentNEstPasEnvoye() {
    faux.repondre("POST", NotificationKernelAdapter.LIVRAISONS, 201, LIVRAISON);

    adaptateur.notifier(CONTEXTE,
        new Notification(DESTINATAIRE, Canal.EMAIL, null, "Budget atteint à 80 %.")).block();

    JsonNode corps = JsonMapper.shared().readTree(faux.seuleRequete().texte());
    assertThat(corps.has("subject")).isFalse();
    assertThat(corps.get("channel").asString()).isEqualTo("EMAIL");
  }

  @Test
  void unRefusDuKernelRemonte() {
    faux.repondre("POST", NotificationKernelAdapter.LIVRAISONS, 400, "{\"message\":\"invalide\"}");

    assertThatThrownBy(() -> adaptateur.notifier(CONTEXTE,
        new Notification(DESTINATAIRE, Canal.IN_APP, null, "Essai")).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(400));
  }

  @Test
  void uneNotificationSansMessageEstRefusee() {
    assertThatThrownBy(() -> new Notification(DESTINATAIRE, Canal.IN_APP, "Sujet", " "))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new Notification(null, Canal.IN_APP, "Sujet", "Texte"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
