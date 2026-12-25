package com.yowyob.smartexpense.adapter.in.web.journal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.yowyob.smartexpense.adapter.in.web.ApiExceptionHandler;
import com.yowyob.smartexpense.adapter.in.web.securite.ContexteUtilisateurResolver;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import com.yowyob.smartexpense.application.service.JournalApplicationService;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.JwtMutator;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;

/** Le journal ne se lit qu'avec la permission, et seulement pour son organisation (ESF-177). */
class JournalControllerTest {

  private static final UUID TENANT = UUID.fromString("11111111-1111-1111-1111-111111111111");
  private static final UUID ORGANISATION = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private JournalPort journal;
  private WebTestClient client;

  private static JwtMutator jeton(String... permissions) {
    return mockJwt().jwt(jwt -> jwt
        .subject("u-1")
        .claim("tenantId", TENANT.toString())
        .claim("organizationId", ORGANISATION.toString())
        .claim("permissions", List.of(permissions)));
  }

  @BeforeEach
  void preparer() {
    journal = mock(JournalPort.class);
    client = WebTestClient
        .bindToController(new JournalController(new JournalApplicationService(journal)))
        .controllerAdvice(new ApiExceptionHandler())
        .argumentResolvers(r -> r.addCustomResolver(new ContexteUtilisateurResolver()))
        .apply(springSecurity())
        .configureClient()
        .build();
  }

  @Test
  void sansLaPermissionRepondre403() {
    client.mutateWith(jeton("smartexpense.depense.lire")).get().uri("/api/journal")
        .exchange()
        .expectStatus().isForbidden()
        .expectBody()
        .jsonPath("$.details.permission").isEqualTo("smartexpense.journal.lire");

    verify(journal, never()).lister(any(), any(), any());
  }

  @Test
  void avecLaPermissionLireLeJournalDeSonOrganisation() {
    EntreeJournal entree = new EntreeJournal(UUID.randomUUID(), TENANT, ORGANISATION, "u-2",
        "depense.validee", "depense", "d-1", "SOUMISE", "VALIDEE", null, null, "corr-1",
        Instant.parse("2026-12-25T10:00:00Z"));
    when(journal.lister(eq(TENANT), eq(ORGANISATION), any())).thenReturn(Flux.just(entree));

    client.mutateWith(jeton("smartexpense.journal.lire")).get()
        .uri("/api/journal?objetType=depense&objetId=d-1&taille=20")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$[0].action").isEqualTo("depense.validee")
        .jsonPath("$[0].auteur").isEqualTo("u-2")
        .jsonPath("$[0].correlationId").isEqualTo("corr-1")
        .jsonPath("$[0].tenantId").doesNotExist();

    verify(journal).lister(TENANT, ORGANISATION, new FiltreJournal("depense", "d-1", 0, 20));
  }

  @Test
  void tailleHorsLimitesRepondre400() {
    client.mutateWith(jeton("smartexpense.journal.lire")).get().uri("/api/journal?taille=500")
        .exchange()
        .expectStatus().isBadRequest();
  }
}
