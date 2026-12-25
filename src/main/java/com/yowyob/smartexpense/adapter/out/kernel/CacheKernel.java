package com.yowyob.smartexpense.adapter.out.kernel;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import reactor.core.publisher.Mono;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JavaType;
import tools.jackson.databind.json.JsonMapper;

/**
 * Cache Redis des lectures du Kernel (K4, P2) : une organisation change rarement, inutile de la
 * redemander au Kernel à chaque requête. Créé par {@code config/CacheConfiguration}.
 *
 * <ul>
 *   <li>Clé {@code smartexpense:kernel:<objet>:<tenant>:<organisation>} : jamais sans le tenant ni
 *       l'organisation. La clé ne contient pas l'utilisateur : ne garder que ce que tout membre de
 *       l'organisation peut voir.
 *   <li>Durée de vie : {@code smartexpense.cache.duree-kernel}, 10 minutes par défaut ; 0 coupe le
 *       cache.
 *   <li>Redis en panne ou valeur illisible : la lecture va au Kernel et la requête aboutit. Après
 *       une panne, Redis est laissé de côté {@link #PAUSE_APRES_PANNE}, avec un seul
 *       avertissement dans le journal.
 *   <li>Une erreur ou une réponse vide du Kernel n'est pas gardée.
 * </ul>
 */
public class CacheKernel {

  static final String PREFIXE = "smartexpense:kernel:";
  static final Duration DELAI_REDIS = Duration.ofSeconds(1);
  static final Duration PAUSE_APRES_PANNE = Duration.ofSeconds(30);

  private static final Logger LOGGER = LoggerFactory.getLogger(CacheKernel.class);

  private final ReactiveStringRedisTemplate redis;
  private final Duration duree;
  private final Clock horloge;
  private final JsonMapper json = JsonMapper.shared();
  private final AtomicReference<Instant> pauseJusqua = new AtomicReference<>(Instant.MIN);

  /**
   * @param redis le client Redis, ou {@code null} pour tout lire au Kernel
   * @param duree la durée de vie d'une valeur ; nulle ou négative, le cache est coupé
   * @param horloge l'heure, réglable dans les tests
   */
  public CacheKernel(ReactiveStringRedisTemplate redis, Duration duree, Clock horloge) {
    boolean coupe = duree == null || duree.isZero() || duree.isNegative();
    this.redis = coupe ? null : redis;
    this.duree = duree;
    this.horloge = horloge;
  }

  /** Sans Redis : chaque lecture va au Kernel. */
  public static CacheKernel sansCache() {
    return new CacheKernel(null, Duration.ZERO, Clock.systemUTC());
  }

  /** L'objet du cache, sinon celui de {@code chargement}, gardé pour les lectures suivantes. */
  public <T> Mono<T> lire(
      String objet, ContexteUtilisateur contexte, Class<T> type, Supplier<Mono<T>> chargement) {
    return lire(cle(objet, contexte), json.getTypeFactory().constructType(type), chargement);
  }

  /** Comme {@link #lire}, pour une liste. */
  public <T> Mono<List<T>> lireListe(
      String objet,
      ContexteUtilisateur contexte,
      Class<T> element,
      Supplier<Mono<List<T>>> chargement) {
    return lire(cle(objet, contexte),
        json.getTypeFactory().constructCollectionType(List.class, element), chargement);
  }

  static String cle(String objet, ContexteUtilisateur contexte) {
    return PREFIXE + objet + ":" + contexte.tenantId() + ":" + contexte.organisationId();
  }

  private <T> Mono<T> lire(String cle, JavaType type, Supplier<Mono<T>> chargement) {
    Mono<T> charger = Mono.defer(chargement);
    if (!actif()) {
      return charger;
    }
    return redis.opsForValue().get(cle)
        .timeout(DELAI_REDIS)
        .map(texte -> this.<T>relire(cle, texte, type))
        .onErrorResume(erreur -> {
          panne(erreur);
          return Mono.just(Optional.empty());
        })
        .defaultIfEmpty(Optional.empty())
        .flatMap(trouvee -> trouvee.map(Mono::just)
            .orElseGet(() -> charger.flatMap(valeur -> garder(cle, valeur).thenReturn(valeur))));
  }

  private <T> Optional<T> relire(String cle, String texte, JavaType type) {
    try {
      return Optional.ofNullable(json.readValue(texte, type));
    } catch (JacksonException erreur) {
      LOGGER.warn("Valeur illisible dans le cache ({}) : relue au Kernel.", cle);
      return Optional.empty();
    }
  }

  private Mono<Void> garder(String cle, Object valeur) {
    if (!actif()) {
      return Mono.empty();
    }
    String texte;
    try {
      texte = json.writeValueAsString(valeur);
    } catch (JacksonException erreur) {
      LOGGER.warn("Valeur impossible à mettre en cache ({}) : {}", cle, erreur.getMessage());
      return Mono.empty();
    }
    return redis.opsForValue().set(cle, texte, duree)
        .timeout(DELAI_REDIS)
        .onErrorResume(erreur -> {
          panne(erreur);
          return Mono.just(false);
        })
        .then();
  }

  private boolean actif() {
    return redis != null && !horloge.instant().isBefore(pauseJusqua.get());
  }

  private void panne(Throwable erreur) {
    Instant maintenant = horloge.instant();
    Instant precedente = pauseJusqua.getAndSet(maintenant.plus(PAUSE_APRES_PANNE));
    if (!maintenant.isBefore(precedente)) {
      LOGGER.warn("Cache Redis injoignable ({}) : lectures directes au Kernel pendant {} s.",
          erreur.toString(), PAUSE_APRES_PANNE.toSeconds());
    }
  }
}
