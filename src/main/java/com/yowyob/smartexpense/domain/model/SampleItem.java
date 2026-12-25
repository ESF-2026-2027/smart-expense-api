package com.yowyob.smartexpense.domain.model;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

public record SampleItem(UUID id, UUID tenantId, String name, Instant createdAt) {
    public static SampleItem create(UUID tenantId, String name) {
        if (tenantId == null) throw new IllegalArgumentException("tenantId is required");
        if (name == null || name.isBlank()) throw new IllegalArgumentException("name is required");
        // PostgreSQL garde l'heure à la microseconde près : la couper dès ici donne la même heure
        // dans la réponse de la création et dans les lectures suivantes.
        Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        return new SampleItem(UUID.randomUUID(), tenantId, name.trim(), now);
    }
}
