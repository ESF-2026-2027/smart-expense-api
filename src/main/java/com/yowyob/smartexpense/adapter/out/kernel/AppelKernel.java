package com.yowyob.smartexpense.adapter.out.kernel;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.ResolvableType;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

/**
 * Appels typés au Kernel (K4, P2), communs à tous les adaptateurs.
 *
 * <ul>
 *   <li>{@code X-Tenant-Id} et {@code X-Organization-Id} viennent du {@link ContexteUtilisateur},
 *       à la place du tenant fixe ; le jeton de l'utilisateur et la corrélation sont ajoutés par
 *       {@link KernelWebClientConfiguration}.
 *   <li>L'enveloppe {@code {success, data}} est retirée : seul {@code data} est rendu, en objet
 *       typé. {@code success: false} devient une erreur.
 *   <li>Une réponse d'erreur du Kernel devient une {@link KernelApiException} qui garde son
 *       statut ; Kernel injoignable : 503 ; pas de réponse en {@link #DELAI} : 504 ; réponse
 *       illisible : 502. {@code ApiExceptionHandler} choisit ensuite ce que voit le client.
 * </ul>
 *
 * <p>Chemins : ceux du Swagger du Kernel, avec des variables, par exemple
 * {@code "/api/organizations/{organizationId}"}. Les messages d'erreur citent le chemin sans les
 * identifiants.
 */
@Component
public class AppelKernel {

  static final Duration DELAI = Duration.ofSeconds(10);

  private final WebClient kernel;
  private final Duration delai;

  @Autowired
  public AppelKernel(WebClient kernelWebClient) {
    this(kernelWebClient, DELAI);
  }

  /** Pour les tests : un délai court évite d'attendre dix secondes. */
  AppelKernel(WebClient kernelWebClient, Duration delai) {
    this.kernel = kernelWebClient;
    this.delai = delai;
  }

  /** GET d'un objet ; vide si le Kernel répond sans {@code data}. */
  public <T> Mono<T> lire(
      ContexteUtilisateur contexte, Class<T> type, String chemin, Object... variables) {
    return appeler(kernel.get().uri(chemin, variables), contexte, enveloppe(type), chemin);
  }

  /** GET d'une liste ; vide si le Kernel répond sans {@code data}. */
  public <T> Mono<List<T>> lireListe(
      ContexteUtilisateur contexte, Class<T> element, String chemin, Object... variables) {
    return appeler(kernel.get().uri(chemin, variables), contexte, enveloppeDeListe(element), chemin)
        .defaultIfEmpty(List.of());
  }

  /**
   * POST JSON dont la réponse n'est pas lue, par exemple l'envoi d'une notification : seul le
   * statut compte.
   */
  public Mono<Void> envoyer(
      ContexteUtilisateur contexte, Object corps, String chemin, Object... variables) {
    Mono<Void> appel = kernel.post().uri(chemin, variables)
        .headers(entetes -> enTetesDuContexte(entetes, contexte))
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(corps)
        .retrieve()
        .toBodilessEntity()
        .then();
    return garder(appel, chemin);
  }

  /** POST multipart, par exemple le dépôt d'un fichier ; rend le {@code data} de la réponse. */
  public <T> Mono<T> deposer(
      ContexteUtilisateur contexte,
      MultiValueMap<String, HttpEntity<?>> parties,
      Class<T> type,
      String chemin,
      Object... variables) {
    WebClient.RequestHeadersSpec<?> requete = kernel.post().uri(chemin, variables)
        .contentType(MediaType.MULTIPART_FORM_DATA)
        .body(BodyInserters.fromMultipartData(parties));
    return appeler(requete, contexte, enveloppe(type), chemin);
  }

  private <T> Mono<T> appeler(
      WebClient.RequestHeadersSpec<?> requete,
      ContexteUtilisateur contexte,
      ParameterizedTypeReference<EnveloppeKernel<T>> type,
      String chemin) {
    Mono<EnveloppeKernel<T>> reponse = requete
        .headers(entetes -> enTetesDuContexte(entetes, contexte))
        .retrieve()
        .bodyToMono(type);
    return garder(reponse, chemin).flatMap(enveloppe -> deballer(enveloppe, chemin));
  }

  private static void enTetesDuContexte(HttpHeaders entetes, ContexteUtilisateur contexte) {
    entetes.set("X-Tenant-Id", contexte.tenantId().toString());
    entetes.set("X-Organization-Id", contexte.organisationId().toString());
  }

  private static <T> Mono<T> deballer(EnveloppeKernel<T> enveloppe, String chemin) {
    if (Boolean.FALSE.equals(enveloppe.success())) {
      return Mono.error(new KernelApiException(502, "Kernel " + chemin + " a refusé ("
          + enveloppe.errorCode() + ") : " + enveloppe.message()));
    }
    return Mono.justOrEmpty(enveloppe.data());
  }

  private <T> Mono<T> garder(Mono<T> appel, String chemin) {
    return appel
        .timeout(delai)
        .onErrorMap(WebClientResponseException.class, erreur -> new KernelApiException(
            erreur.getStatusCode().value(),
            "Kernel " + chemin + " a répondu " + erreur.getStatusCode().value(), erreur))
        .onErrorMap(WebClientRequestException.class, erreur -> new KernelApiException(
            503, "Kernel " + chemin + " injoignable : " + erreur.getMessage(), erreur))
        .onErrorMap(TimeoutException.class, erreur -> new KernelApiException(
            504, "Kernel " + chemin + " sans réponse en " + delai.toMillis() + " ms", erreur))
        // Le reste : réponse illisible (pas du JSON, autre forme), ou corps impossible à écrire.
        .onErrorMap(erreur -> !(erreur instanceof KernelApiException), erreur ->
            new KernelApiException(502, "Kernel " + chemin + " : réponse illisible ("
                + erreur.getClass().getSimpleName() + " : " + erreur.getMessage() + ")", erreur));
  }

  @SuppressWarnings("unchecked")
  private static <T> ParameterizedTypeReference<EnveloppeKernel<T>> enveloppe(Class<T> type) {
    return (ParameterizedTypeReference<EnveloppeKernel<T>>) (ParameterizedTypeReference<?>)
        ParameterizedTypeReference.forType(
            ResolvableType.forClassWithGenerics(EnveloppeKernel.class, type).getType());
  }

  @SuppressWarnings("unchecked")
  private static <T> ParameterizedTypeReference<EnveloppeKernel<List<T>>> enveloppeDeListe(
      Class<T> element) {
    ResolvableType liste = ResolvableType.forClassWithGenerics(List.class, element);
    return (ParameterizedTypeReference<EnveloppeKernel<List<T>>>) (ParameterizedTypeReference<?>)
        ParameterizedTypeReference.forType(
            ResolvableType.forClassWithGenerics(EnveloppeKernel.class, liste).getType());
  }
}
