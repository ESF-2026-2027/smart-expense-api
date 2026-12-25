package com.yowyob.smartexpense.application.port.out.kernel;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import reactor.core.publisher.Mono;

/**
 * Ce que SmartExpense demande au service Notification du Kernel (K4, P2) : prévenir un
 * utilisateur, par exemple d'une dépense rejetée ou d'un budget atteint à 80 %.
 *
 * <p>Deux implémentations : {@code NotificationKernelAdapter} pour le vrai Kernel et
 * {@code NotificationBouchon} pour le profil {@code bouchon}.
 *
 * <p>Une notification accompagne une action déjà faite. Si son envoi échoue, l'action ne doit pas
 * être annulée : le cas d'utilisation journalise l'échec et continue, par exemple avec
 * {@code .onErrorResume(...)}.
 */
public interface NotificationPort {

  /** Confie la notification au Kernel, qui la livre sur le canal demandé. */
  Mono<Void> notifier(ContexteUtilisateur contexte, Notification notification);
}
