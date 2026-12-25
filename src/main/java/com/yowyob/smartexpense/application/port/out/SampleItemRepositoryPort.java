package com.yowyob.smartexpense.application.port.out;

import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.smartexpense.domain.model.SampleItem;

public interface SampleItemRepositoryPort {

    /** Enregistre un nouvel élément ; son identifiant est déjà fixé par le domaine. */
    Mono<SampleItem> insert(SampleItem item);

    Flux<SampleItem> findByTenantId(UUID tenantId);
}
