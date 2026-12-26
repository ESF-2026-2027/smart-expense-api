package com.yowyob.smartexpense.adapter.out.persistence.prevision;

import com.yowyob.smartexpense.application.port.out.prevision.PrevisionRepositoryPort;
import com.yowyob.smartexpense.domain.model.ConflitException;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
class PrevisionRepositoryAdapter implements PrevisionRepositoryPort {

  private final PrevisionR2dbcRepository repository;

  PrevisionRepositoryAdapter(PrevisionR2dbcRepository repository) {
    this.repository = repository;
  }

  @Override
  public Mono<Prevision> enregistrer(Prevision prevision) {
    return repository.save(versEntite(prevision))
        .map(PrevisionRepositoryAdapter::versDomaine)
        // Seule contrainte d'unicité, à part la clé primaire : uk_previsions_depense.
        .onErrorMap(DuplicateKeyException.class,
            erreur -> new ConflitException("Cette dépense réalise déjà une autre prévision."));
  }

  @Override
  public Mono<Prevision> trouver(UUID tenantId, UUID organisationId, UUID id) {
    return repository.findByTenantIdAndOrganisationIdAndId(tenantId, organisationId, id)
        .map(PrevisionRepositoryAdapter::versDomaine);
  }

  @Override
  public Flux<Prevision> lister(
      UUID tenantId, UUID organisationId, StatutPrevision statut, int page, int taille) {
    return repository
        .lister(tenantId, organisationId, statut == null ? null : statut.name(), taille,
            (long) page * taille)
        .map(PrevisionRepositoryAdapter::versDomaine);
  }

  @Override
  public Mono<BigDecimal> totalPrevu(
      UUID tenantId, UUID organisationId, String categorie, LocalDate debut, LocalDate fin) {
    return repository.totalPrevu(tenantId, organisationId, categorie, debut, fin);
  }

  private static PrevisionEntity versEntite(Prevision p) {
    return new PrevisionEntity(p.id(), p.tenantId(), p.organisationId(), p.auteurId(),
        p.categorie(), p.libelle(), p.montant(), p.datePrevue(), p.statut().name(), p.depenseId(),
        p.creeLe(), p.version());
  }

  private static Prevision versDomaine(PrevisionEntity e) {
    return new Prevision(e.id(), e.tenantId(), e.organisationId(), e.auteurId(), e.categorie(),
        e.libelle(), e.montant(), e.datePrevue(), StatutPrevision.valueOf(e.statut()),
        e.depenseId(), e.creeLe(), e.version());
  }
}
