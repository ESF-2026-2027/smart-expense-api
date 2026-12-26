package com.yowyob.smartexpense.adapter.out.persistence.prevision;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Table;

/**
 * {@code @Version} est indispensable avec un identifiant créé par l'application : sans elle, Spring
 * Data croit que la ligne existe et exécute un UPDATE sans effet au lieu d'un INSERT. Elle détecte aussi deux modifications simultanées.
 */
@Table("previsions")
record PrevisionEntity(
    @Id UUID id,
    UUID tenantId,
    UUID organisationId,
    String auteurId,
    String categorie,
    String libelle,
    BigDecimal montant,
    LocalDate datePrevue,
    String statut,
    UUID depenseId,
    Instant creeLe,
    @Version Long version) {
}
