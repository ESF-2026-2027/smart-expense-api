package com.yowyob.smartexpense.adapter.out.kernel.bouchon;

import com.yowyob.smartexpense.application.port.out.kernel.Notification;
import com.yowyob.smartexpense.application.port.out.kernel.NotificationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * {@link NotificationPort} sans le Kernel, pour le profil {@code bouchon} : la notification est
 * écrite dans le journal du backend et gardée en mémoire, rien n'est envoyé.
 *
 * <p>Un test qui lance l'application avec ce profil vérifie ce qui aurait été envoyé avec
 * {@link #envoyees()}.
 */
@Component
@Profile("bouchon")
public class NotificationBouchon implements NotificationPort {

  /** Au-delà, les plus anciennes sont oubliées. */
  static final int GARDEES = 100;

  private static final Logger LOGGER = LoggerFactory.getLogger(NotificationBouchon.class);

  private final Deque<Notification> envoyees = new ConcurrentLinkedDeque<>();

  @Override
  public Mono<Void> notifier(ContexteUtilisateur contexte, Notification notification) {
    return Mono.fromRunnable(() -> {
      LOGGER.info("Notification non envoyée (bouchon) à {} par {} : {}",
          notification.destinataireId(), notification.canal(), notification.sujet());
      envoyees.addLast(notification);
      while (envoyees.size() > GARDEES) {
        envoyees.pollFirst();
      }
    });
  }

  /** Les dernières notifications, de la plus ancienne à la plus récente. */
  public List<Notification> envoyees() {
    return List.copyOf(envoyees);
  }

  /** Vide la mémoire, entre deux tests. */
  public void oublier() {
    envoyees.clear();
  }
}
