package com.yowyob.smartexpense.application.port.out.kernel;

/**
 * Ce que SmartExpense demande au service Organisation du Kernel (K4, P2), par exemple le nom
 * d'une organisation ou de ses agences.
 *
 * <p>Squelette : les méthodes s'ajoutent avec les lots qui en ont besoin, en objets typés et
 * jamais en chaîne JSON. Chaque méthode a deux implémentations : {@code OrganisationKernelAdapter}
 * pour le vrai Kernel et {@code OrganisationBouchon} pour le profil {@code bouchon}.
 */
public interface OrganisationPort {
}
