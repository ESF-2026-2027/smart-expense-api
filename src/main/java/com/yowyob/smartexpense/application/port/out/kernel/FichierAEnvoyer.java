package com.yowyob.smartexpense.application.port.out.kernel;

/**
 * Un fichier à confier au Kernel, par exemple le justificatif d'une dépense.
 *
 * @param nom le nom du fichier, extension comprise
 * @param typeContenu son type MIME, par exemple {@code application/pdf}
 * @param contenu ses octets
 */
public record FichierAEnvoyer(String nom, String typeContenu, byte[] contenu) {

  public FichierAEnvoyer {
    if (nom == null || nom.isBlank()) {
      throw new IllegalArgumentException("nom est obligatoire");
    }
    if (typeContenu == null || typeContenu.isBlank()) {
      throw new IllegalArgumentException("typeContenu est obligatoire");
    }
    if (contenu == null || contenu.length == 0) {
      throw new IllegalArgumentException("le fichier est vide");
    }
  }
}
