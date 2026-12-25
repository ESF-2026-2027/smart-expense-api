package com.yowyob.smartexpense.adapter.in.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

class CorrelationIdFilterTest {

  private final CorrelationIdFilter filtre = new CorrelationIdFilter();

  private record Vu(String reponse, String attribut, String contexte) {
  }

  private Vu passer(MockServerHttpRequest requete) {
    MockServerWebExchange echange = MockServerWebExchange.from(requete);
    AtomicReference<String> contexte = new AtomicReference<>();
    WebFilterChain suite = exchange -> Mono.deferContextual(vue -> {
      contexte.set(CorrelationIdFilter.depuis(vue).orElse(null));
      return Mono.empty();
    });
    filtre.filter(echange, suite).block();
    return new Vu(echange.getResponse().getHeaders().getFirst(CorrelationIdFilter.ENTETE),
        CorrelationIdFilter.depuis(echange), contexte.get());
  }

  @Test
  void reprendreLIdentifiantDuBff() {
    Vu vu = passer(MockServerHttpRequest.get("/api/moi").header("X-Correlation-Id", "bff-42.a_b:c").build());

    assertThat(vu.reponse()).isEqualTo("bff-42.a_b:c");
    assertThat(vu.attribut()).isEqualTo("bff-42.a_b:c");
    assertThat(vu.contexte()).isEqualTo("bff-42.a_b:c");
  }

  @Test
  void creerUnIdentifiantSansEnTete() {
    Vu vu = passer(MockServerHttpRequest.get("/api/moi").build());

    assertThat(UUID.fromString(vu.reponse())).isNotNull();
    assertThat(vu.contexte()).isEqualTo(vu.reponse());
  }

  @Test
  void remplacerUneValeurMalFormee() {
    Vu vu = passer(MockServerHttpRequest.get("/api/moi")
        .header("X-Correlation-Id", "x\r\nInjection: oui").build());

    assertThat(vu.reponse()).doesNotContain("Injection");
    assertThat(UUID.fromString(vu.reponse())).isNotNull();
  }

  @Test
  void remplacerUneValeurTropLongue() {
    Vu vu = passer(MockServerHttpRequest.get("/api/moi").header("X-Correlation-Id", "a".repeat(101)).build());

    assertThat(vu.reponse()).hasSize(36);
  }
}
