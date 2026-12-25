package com.yowyob.smartexpense.adapter.out.kernel;

import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.CONTEXTE;
import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.ORGANISATION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.FichierAEnvoyer;
import com.yowyob.smartexpense.application.port.out.kernel.FichierDepose;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** {@link FichierKernelAdapter} : le multipart envoyé et les réponses du Kernel. */
class FichierKernelAdapterTest {

  private static final UUID FICHIER = UUID.fromString("dddddddd-0000-0000-0000-000000000001");
  private static final byte[] OCTETS = "%PDF-essai".getBytes(StandardCharsets.UTF_8);
  private static final FichierAEnvoyer RECU =
      new FichierAEnvoyer("recu.pdf", "application/pdf", OCTETS);

  private FauxKernel faux;
  private FichierKernelAdapter adaptateur;

  @BeforeEach
  void demarrer() {
    faux = FauxKernel.demarrer();
    adaptateur = new FichierKernelAdapter(faux.appel());
  }

  @AfterEach
  void arreter() {
    faux.close();
  }

  @Test
  void deposerEnvoieUnFichierPriveEnMultipart() {
    faux.repondre("POST", FichierKernelAdapter.FICHIERS, 201, """
        {"success":true,"data":{"id":"%s","organizationId":"%s","uploadedByUserId":"u-1",
         "fileName":"recu.pdf","contentType":"application/pdf","size":10,
         "analysisStatus":"PENDING","visibility":"PRIVATE"}}""".formatted(FICHIER, ORGANISATION));

    FichierDepose depose = adaptateur.deposer(CONTEXTE, RECU).block();

    assertThat(depose).isEqualTo(
        new FichierDepose(FICHIER, "recu.pdf", "application/pdf", 10, "PENDING"));
    FauxKernel.Requete requete = faux.seuleRequete();
    assertThat(requete.entete("Content-Type")).startsWith("multipart/form-data");
    assertThat(requete.texte())
        .contains("name=\"file\"; filename=\"recu.pdf\"")
        .contains("Content-Type: application/pdf")
        .contains("%PDF-essai")
        .containsPattern("name=\"public\"[\\s\\S]*?\\r\\n\\r\\nfalse\\r\\n");
  }

  @Test
  void unChampAbsentReprendLaValeurEnvoyee() {
    faux.repondre("POST", FichierKernelAdapter.FICHIERS, 201,
        "{\"success\":true,\"data\":{\"id\":\"%s\"}}".formatted(FICHIER));

    assertThat(adaptateur.deposer(CONTEXTE, RECU).block()).isEqualTo(
        new FichierDepose(FICHIER, "recu.pdf", "application/pdf", OCTETS.length, null));
  }

  @Test
  void uneReponseSansIdentifiantDevientUne502() {
    faux.repondre("POST", FichierKernelAdapter.FICHIERS, 201,
        "{\"success\":true,\"data\":{\"fileName\":\"recu.pdf\"}}");

    assertThatThrownBy(() -> adaptateur.deposer(CONTEXTE, RECU).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(502));
  }

  @Test
  void uneReponseSansDataDevientUne502() {
    faux.repondre("POST", FichierKernelAdapter.FICHIERS, 201, "{\"success\":true}");

    assertThatThrownBy(() -> adaptateur.deposer(CONTEXTE, RECU).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(502));
  }

  @Test
  void unTypeDeContenuInvalideNeVaPasAuKernel() {
    FichierAEnvoyer mauvais = new FichierAEnvoyer("recu.pdf", "pas-un-type", OCTETS);

    assertThatThrownBy(() -> adaptateur.deposer(CONTEXTE, mauvais).block())
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(faux.requetes()).isEmpty();
  }

  @Test
  void lienTemporaireLuAuKernel() {
    faux.repondre("GET", "/api/files/" + FICHIER + "/signed-url", 200,
        "{\"success\":true,\"data\":{\"url\":\"https://stockage.essai/recu.pdf?signature=abc\"}}");

    assertThat(adaptateur.lienTemporaire(CONTEXTE, FICHIER).block())
        .isEqualTo("https://stockage.essai/recu.pdf?signature=abc");
  }

  @Test
  void unLienAbsentDevientUne502EtUnFichierInconnuUne404() {
    faux.repondre("GET", "/api/files/" + FICHIER + "/signed-url", 200,
        "{\"success\":true,\"data\":{}}");

    assertThatThrownBy(() -> adaptateur.lienTemporaire(CONTEXTE, FICHIER).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(502));
    assertThatThrownBy(() -> adaptateur.lienTemporaire(CONTEXTE, UUID.randomUUID()).block())
        .isInstanceOfSatisfying(KernelApiException.class,
            erreur -> assertThat(erreur.status()).isEqualTo(404));
  }

  @Test
  void unFichierVideEstRefuse() {
    assertThatThrownBy(() -> new FichierAEnvoyer("recu.pdf", "application/pdf", new byte[0]))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
