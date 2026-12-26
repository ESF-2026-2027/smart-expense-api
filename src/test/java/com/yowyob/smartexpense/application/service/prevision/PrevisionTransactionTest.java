package com.yowyob.smartexpense.application.service.prevision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;

import com.yowyob.smartexpense.application.port.in.prevision.PrevisionCommande;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import reactor.core.publisher.Mono;

/**
 * La prévision et son entrée de journal sont écrites ensemble, ou pas du tout. Demande un vrai
 * PostgreSQL, comme {@code JournalR2dbcAdapterTest} :
 *
 * <pre>
 * SMARTEXPENSE_TESTS_POSTGRES=oui DB_HOST=localhost DB_PORT=5433 DB_PASSWORD=… mvn test
 * </pre>
 *
 * <p>Il n'écrit que dans un tenant tiré au hasard, et l'efface à la fin.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("bouchon")
@EnabledIfEnvironmentVariable(named = "SMARTEXPENSE_TESTS_POSTGRES", matches = "oui")
class PrevisionTransactionTest {

  private static final PrevisionCommande COMMANDE = new PrevisionCommande("IT", "Serveur",
      new BigDecimal("1000"), LocalDate.now(PrevisionApplicationService.FUSEAU).plusMonths(1));

  private final ContexteUtilisateur ctx = new ContexteUtilisateur("awa", UUID.randomUUID(),
      UUID.randomUUID(), null,
      Set.of(Permission.BUDGET_GERER.code(), Permission.BUDGET_LIRE.code()));

  @Autowired private PrevisionApplicationService service;
  @Autowired private DatabaseClient base;
  @MockitoSpyBean private JournalPort journal;

  @AfterEach
  void effacer() {
    for (String table : new String[] {"previsions", "journal_actions"}) {
      base.sql("DELETE FROM " + table + " WHERE tenant_id = :tenant")
          .bind("tenant", ctx.tenantId()).then().block();
    }
  }

  @Test
  void chaqueChangementLaisseUneEntree() {
    Prevision creee = service.creer(ctx, COMMANDE).block();
    service.annuler(ctx, creee.id()).block();

    assertThat(journal.lister(ctx.tenantId(), ctx.organisationId(),
            new FiltreJournal("prevision", creee.id().toString(), 0, 50))
        .map(EntreeJournal::action).collectList().block())
        .containsExactly("prevision.annulee", "prevision.creee");
  }

  @Test
  void siLeJournalEchoueRienNeChange() {
    Prevision creee = service.creer(ctx, COMMANDE).block();
    doReturn(Mono.error(new IllegalStateException("journal en panne")))
        .when(journal).enregistrer(any());

    assertThatThrownBy(() -> service.annuler(ctx, creee.id()).block())
        .hasMessageContaining("journal en panne");
    assertThatThrownBy(() -> service.creer(ctx, COMMANDE).block())
        .hasMessageContaining("journal en panne");

    assertThat(service.lister(ctx, null, 0, 50).collectList().block())
        .singleElement()
        .extracting(Prevision::statut)
        .isEqualTo(StatutPrevision.PREVUE);
  }
}
