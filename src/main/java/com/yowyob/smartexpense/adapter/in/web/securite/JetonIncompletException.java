package com.yowyob.smartexpense.adapter.in.web.securite;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeSet;

/**
 * Le jeton est authentique, mais il ne dit pas pour quelle organisation l'utilisateur agit : l'API
 * répond 403.
 *
 * <p>Cas courant : la personne n'a pas encore choisi d'organisation sur Yowyob One ID. Les détails
 * donnent les noms des champs en cause et ceux que porte le jeton, jamais leurs valeurs, pour
 * confirmer les noms des champs sur un vrai jeton (P1).
 */
public class JetonIncompletException extends RuntimeException {

  private final Map<String, String> details;

  public JetonIncompletException(Collection<String> manquants, Collection<String> champsDuJeton) {
    super("Le contexte de travail manque dans le jeton ("
        + String.join(", ", manquants)
        + ") : choisir une organisation sur Yowyob One ID, puis recommencer.");
    Map<String, String> detail = new LinkedHashMap<>();
    detail.put("manquants", String.join(", ", manquants));
    detail.put("champsDuJeton", String.join(", ", new TreeSet<>(champsDuJeton)));
    this.details = Map.copyOf(detail);
  }

  /** Les champs en cause, et les noms des champs présents dans le jeton. */
  public Map<String, String> details() {
    return details;
  }
}
