package com.yowyob.smartexpense.adapter.in.web;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/**
 * Corps commun à toutes les réponses d'erreur de l'API : {@code success}, {@code status},
 * {@code error}, {@code message}, {@code details} s'il y en a, et {@code timestamp}.
 *
 * <p>Le même pour les erreurs des contrôleurs ({@link ApiExceptionHandler}) et pour les refus de
 * Spring Security (jeton absent, invalide ou expiré), pour que le front n'ait qu'une forme à lire.
 */
public final class ReponseErreur {

  private ReponseErreur() {
  }

  public static Map<String, Object> corps(
      HttpStatus statut, String message, Map<String, String> details) {
    Map<String, Object> corps = new LinkedHashMap<>();
    corps.put("success", false);
    corps.put("status", statut.value());
    corps.put("error", statut.getReasonPhrase());
    corps.put("message", message);
    if (details != null && !details.isEmpty()) {
      corps.put("details", details);
    }
    corps.put("timestamp", Instant.now().toString());
    return corps;
  }
}
