package com.yowyob.smartexpense.adapter.out.kernel;

import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.CONTEXTE;
import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.ORGANISATION;
import static com.yowyob.smartexpense.adapter.out.kernel.AppelKernelTest.TENANT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

/** {@link CacheKernel} : ce qui est gardé, et une panne de Redis qui ne fait rien tomber. */
class CacheKernelTest {

  private static final Duration DUREE = Duration.ofMinutes(10);
  private static final String CLE =
      "smartexpense:kernel:organisation:" + TENANT + ":" + ORGANISATION;
  private static final Organisation ORG = new Organisation(ORGANISATION, "ACME", "Acme", true);

  private ReactiveStringRedisTemplate redis;
  private ReactiveValueOperations<String, String> valeurs;
  private HorlogeReglable horloge;
  private CacheKernel cache;
  private AtomicInteger appelsAuKernel;

  @BeforeEach
  @SuppressWarnings("unchecked")
  void preparer() {
    redis = mock(ReactiveStringRedisTemplate.class);
    valeurs = mock(ReactiveValueOperations.class);
    when(redis.opsForValue()).thenReturn(valeurs);
    when(valeurs.set(anyString(), anyString(), any(Duration.class))).thenReturn(Mono.just(true));
    horloge = new HorlogeReglable(Instant.parse("2026-12-25T10:00:00Z"));
    cache = new CacheKernel(redis, DUREE, horloge);
    appelsAuKernel = new AtomicInteger();
  }

  private <T> Supplier<Mono<T>> kernel(T valeur) {
    return () -> {
      appelsAuKernel.incrementAndGet();
      return Mono.justOrEmpty(valeur);
    };
  }

  @Test
  void laCleContientLeTenantEtLOrganisation() {
    assertThat(CacheKernel.cle("organisation", CONTEXTE)).isEqualTo(CLE);
  }

  @Test
  void uneValeurEnCacheEviteLeKernel() {
    when(valeurs.get(CLE)).thenReturn(Mono.just(JsonMapper.shared().writeValueAsString(ORG)));

    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
    assertThat(appelsAuKernel).hasValue(0);
  }

  @Test
  void uneValeurAbsenteEstLueAuKernelPuisGardee() {
    when(valeurs.get(CLE)).thenReturn(Mono.empty());

    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);

    ArgumentCaptor<String> texte = ArgumentCaptor.forClass(String.class);
    verify(valeurs).set(eq(CLE), texte.capture(), eq(DUREE));
    assertThat(JsonMapper.shared().readValue(texte.getValue(), Organisation.class)).isEqualTo(ORG);
    assertThat(appelsAuKernel).hasValue(1);
  }

  @Test
  void uneListeEnCacheEstRelue() {
    List<Agence> agences = List.of(
        new Agence(UUID.randomUUID(), "SIEGE", "Siège", true, true),
        new Agence(UUID.randomUUID(), "DLA", "Douala", false, false));
    String cle = "smartexpense:kernel:agences:" + TENANT + ":" + ORGANISATION;
    when(valeurs.get(cle)).thenReturn(Mono.just(JsonMapper.shared().writeValueAsString(agences)));

    assertThat(cache.lireListe("agences", CONTEXTE, Agence.class, kernel(List.<Agence>of()))
        .block()).isEqualTo(agences);
    assertThat(appelsAuKernel).hasValue(0);
  }

  @Test
  void uneValeurIllisibleEstRelueAuKernelEtRemplacee() {
    when(valeurs.get(CLE)).thenReturn(Mono.just("{pas du json"));

    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
    verify(valeurs).set(eq(CLE), anyString(), eq(DUREE));
  }

  @Test
  void uneErreurOuUneReponseVideDuKernelNEstPasGardee() {
    when(valeurs.get(CLE)).thenReturn(Mono.empty());

    assertThatThrownBy(() -> cache.lire("organisation", CONTEXTE, Organisation.class,
        () -> Mono.<Organisation>error(new KernelApiException(503, "essai"))).block())
        .isInstanceOf(KernelApiException.class);
    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class,
        kernel((Organisation) null)).blockOptional()).isEmpty();
    verify(valeurs, never()).set(anyString(), anyString(), any(Duration.class));
  }

  @Test
  void redisEnPanneLaLectureVaAuKernelPuisRedisEstLaisseDeCote() {
    when(valeurs.get(CLE)).thenReturn(Mono.error(new RedisConnectionFailureException("éteint")));

    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);

    // Pendant la pause, Redis n'est plus appelé et rien n'est gardé.
    verify(valeurs, times(1)).get(CLE);
    verify(valeurs, never()).set(anyString(), anyString(), any(Duration.class));
    assertThat(appelsAuKernel).hasValue(2);

    // Après la pause, Redis est essayé de nouveau.
    horloge.avancer(CacheKernel.PAUSE_APRES_PANNE.plusSeconds(1));
    cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block();
    verify(valeurs, times(2)).get(CLE);
  }

  @Test
  void unRedisMuetEstTraiteCommeEnPanne() {
    when(valeurs.get(CLE)).thenReturn(Mono.never());

    StepVerifier.withVirtualTime(() ->
            cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)))
        .thenAwait(CacheKernel.DELAI_REDIS)
        .expectNext(ORG)
        .verifyComplete();
  }

  @Test
  void uneEcritureEnPanneNEmpechePasLaReponse() {
    when(valeurs.get(CLE)).thenReturn(Mono.empty());
    when(valeurs.set(anyString(), anyString(), any(Duration.class)))
        .thenReturn(Mono.error(new RedisConnectionFailureException("éteint")));

    assertThat(cache.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
  }

  @Test
  void uneDureeNulleOuSansRedisTouteLectureVaAuKernel() {
    CacheKernel coupe = new CacheKernel(redis, Duration.ZERO, horloge);

    assertThat(coupe.lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
    assertThat(CacheKernel.sansCache()
        .lire("organisation", CONTEXTE, Organisation.class, kernel(ORG)).block())
        .isEqualTo(ORG);
    verifyNoInteractions(valeurs);
    assertThat(appelsAuKernel).hasValue(2);
  }

  /** Une horloge qu'un test avance à la main. */
  private static final class HorlogeReglable extends Clock {

    private Instant maintenant;

    HorlogeReglable(Instant depart) {
      this.maintenant = depart;
    }

    void avancer(Duration duree) {
      maintenant = maintenant.plus(duree);
    }

    @Override
    public Instant instant() {
      return maintenant;
    }

    @Override
    public ZoneId getZone() {
      return ZoneOffset.UTC;
    }

    @Override
    public Clock withZone(ZoneId zone) {
      return this;
    }
  }
}
