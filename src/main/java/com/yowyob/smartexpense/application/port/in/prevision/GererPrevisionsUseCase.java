package com.yowyob.smartexpense.application.port.in.prevision;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Dépenses prévisionnelles de l'organisation (UC-30, UC-31). */
public interface GererPrevisionsUseCase {

  /** Les prévisions de l'organisation, de la plus proche à la plus lointaine. */
  Flux<Prevision> lister(ContexteUtilisateur ctx, StatutPrevision statut, int page, int taille);

  Mono<Prevision> creer(ContexteUtilisateur ctx, PrevisionCommande commande);

  Mono<Prevision> modifier(ContexteUtilisateur ctx, UUID id, PrevisionCommande commande);

  Mono<Prevision> annuler(ContexteUtilisateur ctx, UUID id);
}
