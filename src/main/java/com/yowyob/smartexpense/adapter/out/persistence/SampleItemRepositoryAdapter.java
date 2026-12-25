package com.yowyob.smartexpense.adapter.out.persistence;

import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.smartexpense.application.port.out.SampleItemRepositoryPort;
import com.yowyob.smartexpense.domain.model.SampleItem;

/**
 * Exemple à suivre pour une création avec Spring Data R2DBC.
 *
 * <p>Le domaine fixe l'identifiant d'avance ({@code UUID.randomUUID()}). {@code repository.save()}
 * prendrait alors l'objet pour une ligne existante : il ferait un {@code UPDATE} qui ne touche
 * aucune ligne, sans erreur, et rien ne serait enregistré. Une création passe donc par
 * {@link R2dbcEntityTemplate#insert}. {@code repository.save()} ne sert qu'à modifier une ligne qui
 * existe déjà.
 */
@Repository
public class SampleItemRepositoryAdapter implements SampleItemRepositoryPort {
    private final SampleItemR2dbcRepository repository;
    private final R2dbcEntityTemplate template;

    public SampleItemRepositoryAdapter(SampleItemR2dbcRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
    }

    @Override
    public Mono<SampleItem> insert(SampleItem item) {
        return template.insert(toEntity(item)).map(this::toDomain);
    }

    @Override
    public Flux<SampleItem> findByTenantId(UUID tenantId) {
        return repository.findByTenantId(tenantId).map(this::toDomain);
    }

    private SampleItemEntity toEntity(SampleItem item) {
        return new SampleItemEntity(item.id(), item.tenantId(), item.name(), item.createdAt());
    }

    private SampleItem toDomain(SampleItemEntity entity) {
        return new SampleItem(entity.id(), entity.tenantId(), entity.name(), entity.createdAt());
    }
}
