package com.yowyob.smartexpense.adapter.out.persistence.journal;

import static org.springframework.data.domain.Sort.Order.desc;
import static org.springframework.data.domain.Sort.by;
import static org.springframework.data.relational.core.query.Criteria.where;
import static org.springframework.data.relational.core.query.Query.query;

import com.yowyob.smartexpense.adapter.in.web.CorrelationIdFilter;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * {@link JournalPort} sur PostgreSQL, table {@code journal_actions}.
 *
 * <p>Écriture par {@code insert()} et non par {@code save()} d'un dépôt Spring Data : l'identifiant
 * est donné ici, et {@code save()} prendrait alors la ligne pour une ligne existante et ferait un
 * {@code UPDATE} qui ne touche rien, sans erreur. L'écriture rejoint la transaction réactive en
 * cours, s'il y en a une.
 */
@Component
public class JournalR2dbcAdapter implements JournalPort {

  private final R2dbcEntityTemplate template;

  public JournalR2dbcAdapter(R2dbcEntityTemplate template) {
    this.template = template;
  }

  @Override
  public Mono<EntreeJournal> enregistrer(EntreeJournal entree) {
    return Mono.deferContextual(contexte -> {
      // Heure coupée à la microseconde, la précision de PostgreSQL : l'entrée rendue ici et
      // celle relue plus tard ont la même heure.
      EntreeJournal complete = entree.enregistree(UUID.randomUUID(),
          CorrelationIdFilter.depuis(contexte).orElse(null),
          Instant.now().truncatedTo(ChronoUnit.MICROS));
      return template.insert(versEntite(complete)).map(JournalR2dbcAdapter::versEntree);
    });
  }

  @Override
  public Flux<EntreeJournal> lister(UUID tenantId, UUID organisationId, FiltreJournal filtre) {
    Criteria critere = where("tenant_id").is(tenantId).and("organisation_id").is(organisationId);
    if (filtre.objetType() != null) {
      critere = critere.and("objet_type").is(filtre.objetType());
    }
    if (filtre.objetId() != null) {
      critere = critere.and("objet_id").is(filtre.objetId());
    }
    return template.select(JournalActionEntity.class)
        .matching(query(critere)
            .sort(by(desc("horodatage")))
            .limit(filtre.taille())
            .offset((long) filtre.page() * filtre.taille()))
        .all()
        .map(JournalR2dbcAdapter::versEntree);
  }

  private static JournalActionEntity versEntite(EntreeJournal e) {
    return new JournalActionEntity(e.id(), e.tenantId(), e.organisationId(), e.auteur(),
        e.action(), e.objetType(), e.objetId(), e.etatAvant(), e.etatApres(), e.motif(),
        e.sourceId(), e.correlationId(), e.horodatage());
  }

  private static EntreeJournal versEntree(JournalActionEntity e) {
    return new EntreeJournal(e.id(), e.tenantId(), e.organisationId(), e.auteur(), e.action(),
        e.objetType(), e.objetId(), e.etatAvant(), e.etatApres(), e.motif(), e.sourceId(),
        e.correlationId(), e.horodatage());
  }
}
