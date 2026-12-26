package com.yowyob.smartexpense.application.port.in.prevision;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Remplace une prévision par la dépense réelle, pour ne pas compter les deux.
 *
 * <p>À appeler par le module des dépenses (S3, P4) quand une dépense soumise vient d'une
 * prévision, dans la même transaction. Ce n'est pas une route HTTP : seul ce module sait que la
 * dépense existe et appartient à l'organisation. Il a donc déjà contrôlé les droits de l'auteur.
 */
public interface RealiserPrevisionUseCase {

  Mono<Prevision> realiser(ContexteUtilisateur ctx, UUID previsionId, UUID depenseId);
}
