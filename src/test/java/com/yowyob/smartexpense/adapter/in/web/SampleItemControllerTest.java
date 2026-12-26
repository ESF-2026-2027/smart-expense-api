package com.yowyob.smartexpense.adapter.in.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.JwtMutator;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.yowyob.smartexpense.adapter.in.web.securite.ContexteUtilisateurResolver;
import com.yowyob.smartexpense.application.port.in.CreateSampleItemCommand;
import com.yowyob.smartexpense.application.port.in.ManageSampleItemsUseCase;
import com.yowyob.smartexpense.domain.model.SampleItem;

/**
 * Contrat HTTP du contrôleur : statuts, validation et forme des erreurs.
 *
 * Le client est lié directement au contrôleur (pas de contexte Spring Boot complet) : le test est
 * rapide, ne touche ni la base ni le réseau, et ne dépend pas des annotations de « slice » dont le
 * module change d'une version majeure à l'autre. Le jeton est simulé par {@code mockJwt()}.
 */
class SampleItemControllerTest {

    private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID ORGANISATION = UUID.fromString("22222222-2222-2222-2222-222222222222");

    private ManageSampleItemsUseCase useCase;
    private WebTestClient webTestClient;

    /** Un jeton du tenant d'essai, avec une organisation choisie. */
    private static JwtMutator jeton() {
        return mockJwt().jwt(jwt -> jwt
                .subject("u-1")
                .claim("tenantId", TENANT.toString())
                .claim("organizationId", ORGANISATION.toString()));
    }

    @BeforeEach
    void setUp() {
        useCase = mock(ManageSampleItemsUseCase.class);
        webTestClient = WebTestClient
                .bindToController(new SampleItemController(useCase))
                // Le gestionnaire est inclus : on vérifie aussi la forme normalisée des erreurs.
                .controllerAdvice(new ApiExceptionHandler())
                .argumentResolvers(resolveurs -> resolveurs.addCustomResolver(new ContexteUtilisateurResolver()))
                .apply(springSecurity())
                .configureClient()
                .build();
    }

    @Test
    void createReturnsCreated() {
        when(useCase.create(any())).thenReturn(Mono.just(SampleItem.create(TENANT, "Premier")));

        webTestClient.mutateWith(jeton()).post()
                .uri("/api/sample-items")
                .bodyValue(new SampleItemController.CreateRequest("Premier"))
                .exchange()
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.name").isEqualTo("Premier");
    }

    @Test
    void listReturnsItemsOfTenant() {
        when(useCase.listByTenant(TENANT)).thenReturn(Flux.just(SampleItem.create(TENANT, "Premier")));

        webTestClient.mutateWith(jeton()).get()
                .uri("/api/sample-items")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].name").isEqualTo("Premier");
    }

    /** Un en-tête X-Tenant-Id ne change rien : seul le jeton fait foi. */
    @Test
    void tenantVientDuJetonEtNonDUnEnTete() {
        when(useCase.create(any())).thenReturn(Mono.just(SampleItem.create(TENANT, "Premier")));

        webTestClient.mutateWith(jeton()).post()
                .uri("/api/sample-items")
                .header("X-Tenant-Id", UUID.randomUUID().toString())
                .bodyValue(new SampleItemController.CreateRequest("Premier"))
                .exchange()
                .expectStatus().isCreated();

        verify(useCase).create(new CreateSampleItemCommand(TENANT, "Premier"));
    }

    /** Un nom vide doit produire une erreur normalisée, avec le champ en cause, pas une trace. */
    @Test
    void invalidPayloadIsRejectedWithNormalizedError() {
        webTestClient.mutateWith(jeton()).post()
                .uri("/api/sample-items")
                .bodyValue(new SampleItemController.CreateRequest(" "))
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.success").isEqualTo(false)
                .jsonPath("$.message").isEqualTo("La requête est invalide.")
                .jsonPath("$.details.name").isNotEmpty();
    }

    /** Jeton sans organisation choisie : 403 avec le champ manquant, et non 500. */
    @Test
    void jetonSansOrganisationEstRefuse() {
        webTestClient.mutateWith(mockJwt().jwt(jwt -> jwt.claim("tenantId", TENANT.toString()))).get()
                .uri("/api/sample-items")
                .exchange()
                .expectStatus().isForbidden()
                .expectBody()
                .jsonPath("$.details.manquants").isEqualTo("organizationId");
    }

    /** Sans authentification du tout (la chaîne de sécurité n'est pas dans ce test) : 401. */
    @Test
    void sansJetonPasDeContexte() {
        webTestClient.get()
                .uri("/api/sample-items")
                .exchange()
                .expectStatus().isUnauthorized();
    }
}
