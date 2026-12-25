package com.yowyob.smartexpense.adapter.out.persistence.journal;

import static io.r2dbc.spi.ConnectionFactoryOptions.DATABASE;
import static io.r2dbc.spi.ConnectionFactoryOptions.DRIVER;
import static io.r2dbc.spi.ConnectionFactoryOptions.HOST;
import static io.r2dbc.spi.ConnectionFactoryOptions.PASSWORD;
import static io.r2dbc.spi.ConnectionFactoryOptions.PORT;
import static io.r2dbc.spi.ConnectionFactoryOptions.USER;
import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.adapter.in.web.CorrelationIdFilter;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactoryOptions;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import reactor.util.context.Context;

/**
 * L'adaptateur sur un vrai PostgreSQL, qui doit déjà avoir reçu les migrations (lancer le backend
 * une fois). Ne tourne que sur demande, car la CI n'a pas de base :
 *
 * <pre>
 * SMARTEXPENSE_TESTS_POSTGRES=oui DB_HOST=localhost DB_PORT=5433 DB_PASSWORD=… mvn test
 * </pre>
 *
 * <p>Il n'écrit que dans un tenant tiré au hasard, et l'efface à la fin.
 */
@EnabledIfEnvironmentVariable(named = "SMARTEXPENSE_TESTS_POSTGRES", matches = "oui")
class JournalR2dbcAdapterTest {

  private static final Duration DELAI = Duration.ofSeconds(10);

  private final UUID tenant = UUID.randomUUID();
  private final UUID organisation = UUID.randomUUID();
  private R2dbcEntityTemplate template;
  private JournalR2dbcAdapter adaptateur;

  private static String variable(String nom, String parDefaut) {
    String valeur = System.getenv(nom);
    return valeur == null || valeur.isBlank() ? parDefaut : valeur;
  }

  @BeforeEach
  void connecter() {
    ConnectionFactoryOptions options = ConnectionFactoryOptions.builder()
        .option(DRIVER, "postgresql")
        .option(HOST, variable("DB_HOST", "localhost"))
        .option(PORT, Integer.parseInt(variable("DB_PORT", "5432")))
        .option(DATABASE, variable("DB_NAME", "smart-expense"))
        .option(USER, variable("DB_USERNAME", "smart-expense"))
        .option(PASSWORD, variable("DB_PASSWORD", ""))
        .build();
    template = new R2dbcEntityTemplate(ConnectionFactories.get(options));
    adaptateur = new JournalR2dbcAdapter(template);
  }

  @AfterEach
  void effacer() {
    template.getDatabaseClient()
        .sql("DELETE FROM journal_actions WHERE tenant_id = :tenant")
        .bind("tenant", tenant)
        .then()
        .block(DELAI);
  }

  private EntreeJournal entree(String action, String objetId) {
    return EntreeJournal.parService("essai", tenant, organisation)
        .action(action)
        .objet("depense", objetId)
        .etats("SOUMISE", "VALIDEE")
        .construire();
  }

  @Test
  void enregistrerPuisRelireUneEntree() {
    EntreeJournal enregistree = adaptateur.enregistrer(entree("depense.validee", "d-1"))
        .contextWrite(Context.of(CorrelationIdFilter.CLE, "corr-essai"))
        .block(DELAI);

    assertThat(enregistree).isNotNull();
    assertThat(enregistree.id()).isNotNull();
    assertThat(enregistree.correlationId()).isEqualTo("corr-essai");

    List<EntreeJournal> lues = adaptateur
        .lister(tenant, organisation, new FiltreJournal(null, null, 0, 50))
        .collectList().block(DELAI);

    assertThat(lues).singleElement().satisfies(lue -> {
      assertThat(lue.id()).isEqualTo(enregistree.id());
      assertThat(lue.auteur()).isEqualTo("service:essai");
      assertThat(lue.etatApres()).isEqualTo("VALIDEE");
      assertThat(lue.correlationId()).isEqualTo("corr-essai");
      assertThat(lue.horodatage()).isEqualTo(enregistree.horodatage());
    });
  }

  @Test
  void filtrerParObjetEtNeRienRendreDUneAutreOrganisation() {
    adaptateur.enregistrer(entree("depense.soumise", "d-1")).block(DELAI);
    adaptateur.enregistrer(entree("depense.validee", "d-1")).block(DELAI);
    adaptateur.enregistrer(entree("depense.soumise", "d-2")).block(DELAI);

    List<EntreeJournal> deD1 = adaptateur
        .lister(tenant, organisation, new FiltreJournal("depense", "d-1", 0, 50))
        .collectList().block(DELAI);
    List<EntreeJournal> autreOrganisation = adaptateur
        .lister(tenant, UUID.randomUUID(), new FiltreJournal(null, null, 0, 50))
        .collectList().block(DELAI);

    assertThat(deD1).extracting(EntreeJournal::action)
        .containsExactly("depense.validee", "depense.soumise");
    assertThat(autreOrganisation).isEmpty();
  }
}
