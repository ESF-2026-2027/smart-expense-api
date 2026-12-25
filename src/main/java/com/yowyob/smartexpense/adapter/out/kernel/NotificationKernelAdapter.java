package com.yowyob.smartexpense.adapter.out.kernel;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.yowyob.smartexpense.application.port.out.kernel.Notification;
import com.yowyob.smartexpense.application.port.out.kernel.NotificationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * {@link NotificationPort} sur le vrai Kernel (K4, P2).
 *
 * <p>Contrat du Kernel : {@code POST /api/notifications/deliveries} avec une
 * {@code SendNotificationRequest}. Sa réponse, une {@code NotificationDelivery} sans l'enveloppe
 * {@code {success, data}}, n'est pas lue : seul le statut compte.
 */
@Component
@Profile("!bouchon")
public class NotificationKernelAdapter implements NotificationPort {

  static final String LIVRAISONS = "/api/notifications/deliveries";

  private final AppelKernel kernel;

  public NotificationKernelAdapter(AppelKernel kernel) {
    this.kernel = kernel;
  }

  @Override
  public Mono<Void> notifier(ContexteUtilisateur contexte, Notification notification) {
    return kernel.envoyer(contexte, DemandeDeNotification.depuis(notification), LIVRAISONS);
  }

  /** Les champs envoyés d'une {@code SendNotificationRequest} ; les champs vides sont omis. */
  @JsonInclude(JsonInclude.Include.NON_NULL)
  record DemandeDeNotification(
      String recipientUserId, String channel, String subject, String body) {

    static DemandeDeNotification depuis(Notification notification) {
      return new DemandeDeNotification(notification.destinataireId(),
          notification.canal().name(), notification.sujet(), notification.message());
    }
  }
}
