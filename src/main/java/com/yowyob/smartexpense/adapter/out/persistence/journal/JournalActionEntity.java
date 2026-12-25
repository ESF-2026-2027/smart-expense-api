package com.yowyob.smartexpense.adapter.out.persistence.journal;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** Une ligne de la table {@code journal_actions} (changeset 20261225-1400-k3-journal). */
@Table("journal_actions")
public record JournalActionEntity(
    @Id UUID id,
    UUID tenantId,
    UUID organisationId,
    String auteur,
    String action,
    String objetType,
    String objetId,
    String etatAvant,
    String etatApres,
    String motif,
    String sourceId,
    String correlationId,
    Instant horodatage) {
}
