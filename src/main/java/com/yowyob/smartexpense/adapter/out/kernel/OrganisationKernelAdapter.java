package com.yowyob.smartexpense.adapter.out.kernel;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import com.yowyob.smartexpense.application.port.out.kernel.OrganisationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * {@link OrganisationPort} sur le vrai Kernel (K4, P2), avec le cache Redis de
 * {@link CacheKernel}.
 *
 * <p>Contrats du Kernel : {@code GET /api/organizations/{organizationId}} rend une
 * {@code OrganizationResponse}, et {@code GET /api/organizations/{organizationId}/agencies} une
 * liste d'{@code AgencyResponse}, toutes deux dans l'enveloppe {@code {success, data}}.
 */
@Component
@Profile("!bouchon")
public class OrganisationKernelAdapter implements OrganisationPort {

  static final String ORGANISATION = "/api/organizations/{organizationId}";
  static final String AGENCES = "/api/organizations/{organizationId}/agencies";

  private final AppelKernel kernel;
  private final CacheKernel cache;

  public OrganisationKernelAdapter(AppelKernel kernel, CacheKernel cache) {
    this.kernel = kernel;
    this.cache = cache;
  }

  @Override
  public Mono<Organisation> organisation(ContexteUtilisateur contexte) {
    return cache.lire("organisation", contexte, Organisation.class, () -> kernel
        .lire(contexte, OrganisationKernel.class, ORGANISATION, contexte.organisationId())
        .map(OrganisationKernel::versOrganisation));
  }

  @Override
  public Flux<Agence> agences(ContexteUtilisateur contexte) {
    return cache.lireListe("agences", contexte, Agence.class, () -> kernel
            .lireListe(contexte, AgenceKernel.class, AGENCES, contexte.organisationId())
            .map(liste -> liste.stream().map(AgenceKernel::versAgence).toList()))
        .flatMapIterable(liste -> liste);
  }

  /** Le premier nom renseigné, sinon une chaîne vide. */
  static String premierNom(String... noms) {
    for (String nom : noms) {
      if (nom != null && !nom.isBlank()) {
        return nom;
      }
    }
    return "";
  }

  /** Les champs lus d'une {@code OrganizationResponse} ; les autres sont ignorés. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record OrganisationKernel(
      UUID id,
      String code,
      String displayName,
      String longName,
      String shortName,
      String legalName,
      @JsonProperty("isActive") Boolean active) {

    Organisation versOrganisation() {
      return new Organisation(id, code,
          premierNom(displayName, longName, shortName, legalName, code),
          Boolean.TRUE.equals(active));
    }
  }

  /** Les champs lus d'une {@code AgencyResponse} ; les autres sont ignorés. */
  @JsonIgnoreProperties(ignoreUnknown = true)
  record AgenceKernel(
      UUID id,
      String code,
      String name,
      String longName,
      String shortName,
      Boolean active,
      @JsonProperty("isHeadquarter") Boolean siege) {

    Agence versAgence() {
      return new Agence(id, code, premierNom(name, longName, shortName, code),
          Boolean.TRUE.equals(active), Boolean.TRUE.equals(siege));
    }
  }
}
