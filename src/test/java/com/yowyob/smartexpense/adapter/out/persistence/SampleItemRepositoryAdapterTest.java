package com.yowyob.smartexpense.adapter.out.persistence;

import static io.r2dbc.spi.ConnectionFactoryOptions.DATABASE;
import static io.r2dbc.spi.ConnectionFactoryOptions.DRIVER;
import static io.r2dbc.spi.ConnectionFactoryOptions.HOST;
import static io.r2dbc.spi.ConnectionFactoryOptions.PASSWORD;
import static io.r2dbc.spi.ConnectionFactoryOptions.PORT;
import static io.r2dbc.spi.ConnectionFactoryOptions.USER;
import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.domain.model.SampleItem;
import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactoryOptions;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory;

/**
 * L'adaptateur sur un vrai PostgreSQL, qui doit déjà avoir reçu les migrations (lancer le backend
 * une fois). Ne tourne que sur demande, car la CI n'a pas de base :
 *
 * <pre>
 * SMARTEXPENSE_TESTS_POSTGRES=oui DB_HOST=localhost DB_PORT=5433 DB_PASSWORD=… mvn test
 * </pre>
 *
 * <p>Il n'écrit que dans deux tenants tirés au hasard, et les efface à la fin.
 */
@EnabledIfEnvironmentVariable(named = "SMARTEXPENSE_TESTS_POSTGRES", matches = "oui")
class SampleItemRepositoryAdapterTest {

  private static final Duration DELAI = Duration.ofSeconds(10);

  private final UUID tenant = UUID.randomUUID();
  private final UUID autreTenant = UUID.randomUUID();
  private R2dbcEntityTemplate template;
  private SampleItemRepositoryAdapter adaptateur;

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
    SampleItemR2dbcRepository depot =
        new R2dbcRepositoryFactory(template).getRepository(SampleItemR2dbcRepository.class);
    adaptateur = new SampleItemRepositoryAdapter(depot, template);
  }

  @AfterEach
  void effacer() {
    template.getDatabaseClient()
        .sql("DELETE FROM sample_items WHERE tenant_id IN (:tenant, :autre)")
        .bind("tenant", tenant)
        .bind("autre", autreTenant)
        .then()
        .block(DELAI);
  }

  @Test
  void unElementCreeEstEnregistrePuisRelu() {
    SampleItem cree = SampleItem.create(tenant, "Premier");

    adaptateur.insert(cree).block(DELAI);

    // Relu tel qu'il a été créé, heure comprise.
    assertThat(adaptateur.findByTenantId(tenant).collectList().block(DELAI))
        .containsExactly(cree);
  }

  @Test
  void chaqueTenantNeVoitQueSesElements() {
    adaptateur.insert(SampleItem.create(tenant, "À moi")).block(DELAI);
    adaptateur.insert(SampleItem.create(autreTenant, "À l'autre")).block(DELAI);

    assertThat(adaptateur.findByTenantId(tenant).map(SampleItem::name).collectList().block(DELAI))
        .containsExactly("À moi");
  }
}
