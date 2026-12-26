package com.yowyob.smartexpense.application.port.out.prevision;

import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Chaque lecture est limitée à une organisation d'un tenant. */
public interface PrevisionRepositoryPort {

  /** Crée la prévision si sa version est {@code null}, la met à jour sinon. */
  Mono<Prevision> enregistrer(Prevision prevision);

  Mono<Prevision> trouver(UUID tenantId, UUID organisationId, UUID id);

  /** @param statut {@code null} pour tous les statuts */
  Flux<Prevision> lister(
      UUID tenantId, UUID organisationId, StatutPrevision statut, int page, int taille);

  /** Somme des prévisions encore PREVUE d'une catégorie, du premier au dernier jour inclus ; zéro s'il n'y en a pas. */
  Mono<BigDecimal> totalPrevu(
      UUID tenantId, UUID organisationId, String categorie, LocalDate debut, LocalDate fin);
}
