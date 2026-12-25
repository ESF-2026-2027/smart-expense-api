package com.yowyob.smartexpense.application.service;

import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.smartexpense.application.port.in.CreateSampleItemCommand;
import com.yowyob.smartexpense.application.port.in.ManageSampleItemsUseCase;
import com.yowyob.smartexpense.application.port.out.SampleItemRepositoryPort;
import com.yowyob.smartexpense.domain.model.SampleItem;

@Service
public class SampleItemApplicationService implements ManageSampleItemsUseCase {
    private final SampleItemRepositoryPort repository;

    public SampleItemApplicationService(SampleItemRepositoryPort repository) {
        this.repository = repository;
    }

    @Override
    public Mono<SampleItem> create(CreateSampleItemCommand command) {
        return repository.insert(SampleItem.create(command.tenantId(), command.name()));
    }

    @Override
    public Flux<SampleItem> listByTenant(UUID tenantId) {
        return repository.findByTenantId(tenantId);
    }
}

