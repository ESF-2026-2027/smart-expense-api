package com.yowyob.smartexpense.adapter.out.kernel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.FichierAEnvoyer;
import com.yowyob.smartexpense.application.port.out.kernel.FichierDepose;
import com.yowyob.smartexpense.application.port.out.kernel.FichierPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import reactor.core.publisher.Mono;

/**
 * {@link FichierPort} sur le vrai Kernel (K4, P2).
 *
 * <p>Contrats du Kernel : {@code POST /api/files} en multipart (parties {@code file} et
 * {@code public}) rend une {@code StoredFileResponse} ; {@code GET /api/files/{fileId}/signed-url}
 * rend {@code {url}}. Les deux dans l'enveloppe {@code {success, data}}.
 */
@Component
@Profile("!bouchon")
public class FichierKernelAdapter implements FichierPort {

  static final String FICHIERS = "/api/files";
  static final String LIEN = "/api/files/{fileId}/signed-url";

  private final AppelKernel kernel;

  public FichierKernelAdapter(AppelKernel kernel) {
    this.kernel = kernel;
  }

  @Override
  public Mono<FichierDepose> deposer(ContexteUtilisateur contexte, FichierAEnvoyer fichier) {
    return Mono.fromCallable(() -> parties(fichier))
        .flatMap(parties -> kernel.deposer(contexte, parties, FichierKernel.class, FICHIERS))
        .switchIfEmpty(Mono.error(() ->
            new KernelApiException(502, "Kernel " + FICHIERS + " : réponse sans fichier")))
        .map(reponse -> reponse.versFichierDepose(fichier));
  }

  @Override
  public Mono<String> lienTemporaire(ContexteUtilisateur contexte, UUID fichierId) {
    return kernel.lire(contexte, LienKernel.class, LIEN, fichierId)
        .mapNotNull(LienKernel::url)
        .switchIfEmpty(Mono.error(() ->
            new KernelApiException(502, "Kernel " + LIEN + " : réponse sans lien")));
  }

  /** Le fichier, privé : un justificatif ne doit jamais être public. */
  static MultiValueMap<String, HttpEntity<?>> parties(FichierAEnvoyer fichier) {
    MultipartBodyBuilder corps = new MultipartBodyBuilder();
    corps.part("file", new Contenu(fichier.contenu(), fichier.nom()))
        .contentType(MediaType.parseMediaType(fichier.typeContenu()));
    corps.part("public", "false");
    return corps.build();
  }

  /** Les octets, avec le nom que le Kernel lit dans la partie {@code file}. */
  private static final class Contenu extends ByteArrayResource {

    private final String nom;

    Contenu(byte[] octets, String nom) {
      super(octets);
      this.nom = nom;
    }

    @Override
    public String getFilename() {
      return nom;
    }

    @Override
    public boolean equals(Object autre) {
      return super.equals(autre) && autre instanceof Contenu contenu && nom.equals(contenu.nom);
    }

    @Override
    public int hashCode() {
      return super.hashCode() * 31 + nom.hashCode();
    }
  }

  /**
   * Les champs lus d'une {@code StoredFileResponse} ; les autres sont ignorés. Un champ absent
   * reprend la valeur envoyée.
   */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record FichierKernel(
      UUID id, String fileName, String contentType, Long size, String analysisStatus) {

    FichierDepose versFichierDepose(FichierAEnvoyer envoye) {
      if (id == null) {
        throw new KernelApiException(502, "Kernel " + FICHIERS + " : réponse sans identifiant");
      }
      return new FichierDepose(id,
          fileName == null ? envoye.nom() : fileName,
          contentType == null ? envoye.typeContenu() : contentType,
          size == null ? envoye.contenu().length : size,
          analysisStatus);
    }
  }

  /** La réponse de {@code signed-url}. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record LienKernel(String url) {
  }
}
