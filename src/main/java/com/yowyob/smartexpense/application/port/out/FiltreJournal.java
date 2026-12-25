package com.yowyob.smartexpense.application.port.out;

/**
 * Quelles entrées du journal lire : toutes celles de l'organisation, ou celles d'un objet, par
 * pages, des plus récentes aux plus anciennes.
 *
 * @param objetType le type d'objet, ou {@code null} pour tous
 * @param objetId l'objet, ou {@code null} pour tous ; demande {@code objetType}
 * @param page la page, à partir de 0
 * @param taille le nombre d'entrées par page, de 1 à {@link #TAILLE_MAX}
 */
public record FiltreJournal(String objetType, String objetId, int page, int taille) {

  public static final int TAILLE_MAX = 200;

  public FiltreJournal {
    objetType = vide(objetType) ? null : objetType.trim();
    objetId = vide(objetId) ? null : objetId.trim();
    if (objetId != null && objetType == null) {
      throw new IllegalArgumentException("objetId demande objetType");
    }
    if (page < 0) {
      throw new IllegalArgumentException("page doit être positive ou nulle");
    }
    if (taille < 1 || taille > TAILLE_MAX) {
      throw new IllegalArgumentException("taille doit être comprise entre 1 et " + TAILLE_MAX);
    }
  }

  private static boolean vide(String valeur) {
    return valeur == null || valeur.isBlank();
  }
}
