package com.yowyob.smartexpense.adapter.out.persistence.prevision;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

interface PrevisionR2dbcRepository extends ReactiveCrudRepository<PrevisionEntity, UUID> {

  Mono<PrevisionEntity> findByTenantIdAndOrganisationIdAndId(
      UUID tenantId, UUID organisationId, UUID id);

  /** L'identifiant départage les dates égales : sans lui, une ligne pourrait changer de page. */
  @Query("""
      SELECT * FROM previsions
      WHERE tenant_id = :tenantId AND organisation_id = :organisationId
        AND (CAST(:statut AS varchar) IS NULL OR statut = :statut)
      ORDER BY date_prevue, id
      LIMIT :taille OFFSET :decalage
      """)
  Flux<PrevisionEntity> lister(
      UUID tenantId, UUID organisationId, String statut, int taille, long decalage);

  @Query("""
      SELECT COALESCE(SUM(montant), 0) FROM previsions
      WHERE tenant_id = :tenantId AND organisation_id = :organisationId
        AND categorie = :categorie AND statut = 'PREVUE'
        AND date_prevue BETWEEN :debut AND :fin
      """)
  Mono<BigDecimal> totalPrevu(
      UUID tenantId, UUID organisationId, String categorie, LocalDate debut, LocalDate fin);
}
