package com.yowyob.smartexpense.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import co.elastic.clients.transport.rest5_client.low_level.Rest5Client;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchConnectionDetails;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchConnectionDetails.Node;
import org.springframework.boot.elasticsearch.autoconfigure.ElasticsearchRestClientAutoConfiguration;
import org.springframework.boot.health.contributor.ReactiveHealthIndicator;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import reactor.test.StepVerifier;

/**
 * Démarrage du client Elasticsearch selon ELASTICSEARCH_URI, avec la même correspondance
 * qu'application.yml. Aucun Elasticsearch n'est nécessaire : créer le client n'ouvre aucune connexion.
 */
class ElasticsearchConfigurationTest {

    private static final String CORRESPONDANCE = "spring.elasticsearch.uris=${ELASTICSEARCH_URI:http://localhost:9200}";

    private final ApplicationContextRunner sansCorrectif = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ElasticsearchRestClientAutoConfiguration.class))
            .withPropertyValues(CORRESPONDANCE);

    private final ApplicationContextRunner avecCorrectif = sansCorrectif
            .withUserConfiguration(ElasticsearchConfiguration.class);

    @Test
    void sansCorrectifUneUriVideEmpecheLeDemarrage() {
        // Témoin : si ce test échoue, Spring Boot accepte désormais l'URI vide et la classe peut disparaître.
        sansCorrectif.withPropertyValues("ELASTICSEARCH_URI=").run(context -> assertThat(context)
                .getFailure()
                .rootCause()
                .hasMessageContaining("hosts must not be null nor empty"));
    }

    @Test
    void uriVideLeClientVisePortParDefautEtLeDemarrageAboutit() {
        avecCorrectif.withPropertyValues("ELASTICSEARCH_URI=").run(context -> {
            assertThat(context).hasNotFailed().hasSingleBean(Rest5Client.class);
            assertThat(context.getBean(ElasticsearchConnectionDetails.class).getNodes())
                    .extracting(Node::hostname, Node::port)
                    .containsExactly(tuple("localhost", 9200));
        });
    }

    @Test
    void uriVideLeControleDeSanteRepondUnknown() {
        avecCorrectif.withPropertyValues("ELASTICSEARCH_URI=").run(context -> StepVerifier
                .create(context.getBean("elasticsearchHealthIndicator", ReactiveHealthIndicator.class).health())
                .assertNext(health -> assertThat(health.getStatus()).isEqualTo(Status.UNKNOWN))
                .verifyComplete());
    }

    @Test
    void uriRenseigneeSpringBootConfigureSeul() {
        avecCorrectif.withPropertyValues("ELASTICSEARCH_URI=https://recherche.exemple:9243").run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean("elasticsearchHealthIndicator");
            assertThat(context.getBean(ElasticsearchConnectionDetails.class).getNodes())
                    .extracting(Node::hostname, Node::port)
                    .containsExactly(tuple("recherche.exemple", 9243));
        });
    }

    @Test
    void uriAbsenteSpringBootGardeSaValeurParDefaut() {
        avecCorrectif.run(context -> {
            assertThat(context).hasNotFailed().doesNotHaveBean("elasticsearchHealthIndicator");
            assertThat(context.getBean(ElasticsearchConnectionDetails.class).getNodes())
                    .extracting(Node::hostname, Node::port)
                    .containsExactly(tuple("localhost", 9200));
        });
    }
}
