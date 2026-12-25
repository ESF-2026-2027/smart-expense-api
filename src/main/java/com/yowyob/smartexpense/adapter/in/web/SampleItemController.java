package com.yowyob.smartexpense.adapter.in.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.smartexpense.application.port.in.CreateSampleItemCommand;
import com.yowyob.smartexpense.application.port.in.ManageSampleItemsUseCase;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.domain.model.SampleItem;

/**
 * Exemple du générateur, gardé comme modèle : le tenant vient du jeton vérifié
 * ({@link ContexteUtilisateur}), jamais d'un en-tête que le client pourrait choisir.
 */
@RestController
@RequestMapping("/api/sample-items")
public class SampleItemController {
    private final ManageSampleItemsUseCase useCase;

    public SampleItemController(ManageSampleItemsUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SampleItem> create(ContexteUtilisateur contexte,
            @Valid @RequestBody CreateRequest request) {
        return useCase.create(new CreateSampleItemCommand(contexte.tenantId(), request.name()));
    }

    @GetMapping
    public Flux<SampleItem> list(ContexteUtilisateur contexte) {
        return useCase.listByTenant(contexte.tenantId());
    }

    public record CreateRequest(@NotBlank String name) {
    }
}
