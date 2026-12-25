package com.yowyob.smartexpense.application.port.out.kernel;

import java.util.Objects;

/**
 * Un message pour un utilisateur, par exemple « votre dépense a été rejetée ».
 *
 * @param destinataireId l'utilisateur à prévenir, champ {@code sub} de son jeton
 * @param canal par où le prévenir
 * @param sujet l'objet du message
 * @param message le texte
 */
public record Notification(String destinataireId, Canal canal, String sujet, String message) {

  /** Les canaux du Kernel dont SmartExpense se sert. */
  public enum Canal {
    /** Dans les applications Yowyob, sans courriel. */
    IN_APP,
    EMAIL
  }

  public Notification {
    if (destinataireId == null || destinataireId.isBlank()) {
      throw new IllegalArgumentException("destinataireId est obligatoire");
    }
    Objects.requireNonNull(canal, "canal est obligatoire");
    if (message == null || message.isBlank()) {
      throw new IllegalArgumentException("message est obligatoire");
    }
  }
}
