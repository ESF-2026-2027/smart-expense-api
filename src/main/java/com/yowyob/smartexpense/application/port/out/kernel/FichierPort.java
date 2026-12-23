package com.yowyob.smartexpense.application.port.out.kernel;

/**
 * Ce que SmartExpense demande au service File du Kernel (K4, P2) : déposer et relire les
 * justificatifs des dépenses.
 *
 * <p>Squelette : les méthodes s'ajoutent avec les lots qui en ont besoin, en objets typés et
 * jamais en chaîne JSON. Chaque méthode a deux implémentations : {@code FichierKernelAdapter}
 * pour le vrai Kernel et {@code FichierBouchon} pour le profil {@code bouchon}.
 */
public interface FichierPort {
}
