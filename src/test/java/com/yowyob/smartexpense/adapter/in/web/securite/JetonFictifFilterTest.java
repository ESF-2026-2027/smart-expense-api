package com.yowyob.smartexpense.adapter.in.web.securite;

import static org.assertj.core.api.Assertions.assertThat;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.net.InetSocketAddress;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.WebFilterChain;

class JetonFictifFilterTest {

  private static final ContexteUtilisateur FICTIF = new ContexteUtilisateur(
      "utilisateur-fictif",
      UUID.fromString("11111111-1111-1111-1111-111111111111"),
      UUID.fromString("22222222-2222-2222-2222-222222222222"),
      null,
      Set.of("smartexpense.depense.lire"));

  private final JetonFictifFilter filtre = new JetonFictifFilter(FICTIF);

  /** L'utilisateur que la suite de la chaîne voit, ou null. */
  private Authentication vuParLaSuite(MockServerHttpRequest requete) {
    AtomicReference<Authentication> vu = new AtomicReference<>();
    WebFilterChain suite = exchange -> ReactiveSecurityContextHolder.getContext()
        .map(SecurityContext::getAuthentication)
        .doOnNext(vu::set)
        .then();
    filtre.filter(MockServerWebExchange.from(requete), suite).block();
    return vu.get();
  }

  private static MockServerHttpRequest.BaseBuilder<?> depuis(String adresse) {
    return MockServerHttpRequest.get("/api/moi")
        .remoteAddress(new InetSocketAddress(adresse, 50000));
  }

  @Test
  void requeteLocaleSansJetonAgitAuNomDeLUtilisateurFictif() {
    Authentication vu = vuParLaSuite(depuis("127.0.0.1").build());

    assertThat(vu).isNotNull();
    assertThat(vu.getName()).isEqualTo("utilisateur-fictif");
    assertThat(LecteurDeJeton.lire((Jwt) vu.getPrincipal())).isEqualTo(FICTIF);
  }

  @Test
  void requeteLocaleEnIpv6AussiConcernee() {
    assertThat(vuParLaSuite(depuis("::1").build())).isNotNull();
  }

  @Test
  void unVraiJetonEstToujoursVerifie() {
    MockServerHttpRequest requete = depuis("127.0.0.1").header("Authorization", "Bearer abc").build();

    assertThat(vuParLaSuite(requete)).isNull();
  }

  @Test
  void requeteDistanteNEnProfitePas() {
    assertThat(vuParLaSuite(depuis("192.168.1.20").build())).isNull();
  }

  @Test
  void requetePasseeParUnProxyNEnProfitePas() {
    MockServerHttpRequest requete = depuis("127.0.0.1").header("X-Forwarded-For", "203.0.113.9").build();

    assertThat(vuParLaSuite(requete)).isNull();
  }

  @Test
  void sansAdresseConnueRienNEstPrete() {
    assertThat(vuParLaSuite(MockServerHttpRequest.get("/api/moi").build())).isNull();
  }
}
