package com.yowyob.smartexpense.application.port.out.kernel;

/**
 * Ce que SmartExpense demande au service Notification du Kernel (K4, P2) : prévenir un
 * utilisateur, par exemple d'une dépense rejetée ou d'un budget atteint à 80 %.
 *
 * <p>Squelette : les méthodes s'ajoutent avec les lots qui en ont besoin, en objets typés et
 * jamais en chaîne JSON. Chaque méthode a deux implémentations : {@code NotificationKernelAdapter}
 * pour le vrai Kernel et {@code NotificationBouchon} pour le profil {@code bouchon}.
 */
public interface NotificationPort {
}
