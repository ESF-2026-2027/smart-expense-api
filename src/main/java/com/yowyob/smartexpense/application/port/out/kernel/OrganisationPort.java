package com.yowyob.smartexpense.application.port.out.kernel;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Ce que SmartExpense demande au service Organisation du Kernel (K4, P2) : le nom de
 * l'organisation de travail et ses agences, par exemple pour un en-tête de rapport ou le choix de
 * l'agence d'une dépense.
 *
 * <p>Deux implémentations : {@code OrganisationKernelAdapter} pour le vrai Kernel, avec un cache
 * Redis, et {@code OrganisationBouchon} pour le profil {@code bouchon}. Une méthode s'ajoute avec
 * le lot qui en a besoin, en objets typés et jamais en chaîne JSON.
 */
public interface OrganisationPort {

  /** L'organisation du contexte ; vide si le Kernel ne la renvoie pas. */
  Mono<Organisation> organisation(ContexteUtilisateur contexte);

  /** Les agences de l'organisation du contexte, actives ou non. */
  Flux<Agence> agences(ContexteUtilisateur contexte);
}
