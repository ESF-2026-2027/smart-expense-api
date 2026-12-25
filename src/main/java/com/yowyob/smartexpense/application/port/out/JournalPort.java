package com.yowyob.smartexpense.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Journal des actions sensibles (K3, P2) : la validation, le rejet ou l'annulation d'une dépense,
 * la modification d'un budget, et toute transition d'état y laissent une {@link EntreeJournal}.
 *
 * <p>Le changement et son entrée vont ensemble : la méthode de service qui fait les deux est
 * annotée {@code @Transactional}. Si l'écriture du journal échoue, le changement est annulé.
 *
 * <pre>{@code
 * // Méthode annotée @Transactional : la dépense et son entrée sont écrites ensemble, ou pas du tout.
 * public Mono<Depense> rejeter(ContexteUtilisateur ctx, UUID id, String motif) {
 *   ctx.exiger(Permission.DEPENSE_VALIDER);
 *   return depenses.trouver(ctx.tenantId(), ctx.organisationId(), id)
 *       .map(depense -> depense.rejeter(motif))
 *       .flatMap(depenses::enregistrer)
 *       .flatMap(depense -> journal.enregistrer(EntreeJournal.par(ctx)
 *               .action("depense.rejetee").objet("depense", depense.id())
 *               .etats("SOUMISE", "REJETEE").motif(motif).construire())
 *           .thenReturn(depense));
 * }
 * }</pre>
 */
public interface JournalPort {

  /** Enregistre l'entrée, avec son identifiant, son horodatage et la corrélation de la requête. */
  Mono<EntreeJournal> enregistrer(EntreeJournal entree);

  /** Les entrées d'une organisation, des plus récentes aux plus anciennes. */
  Flux<EntreeJournal> lister(UUID tenantId, UUID organisationId, FiltreJournal filtre);
}
