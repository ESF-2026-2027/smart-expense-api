package com.yowyob.smartexpense.adapter.in.web.organisation;

import com.yowyob.smartexpense.application.port.in.ConsulterMonOrganisationUseCase;
import com.yowyob.smartexpense.application.port.in.ConsulterMonOrganisationUseCase.MonOrganisation;
import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

/**
 * {@code GET /api/moi/organisation} : l'organisation du jeton et ses agences, lues au Kernel.
 *
 * <p>Le front s'en sert pour afficher le nom de l'organisation. P1 s'en sert pour vérifier, avec
 * un vrai jeton, toute la chaîne d'un appel au Kernel : jeton relayé, en-têtes, enveloppe, cache.
 */
@RestController
@RequestMapping("/api/moi/organisation")
public class MonOrganisationController {

  private final ConsulterMonOrganisationUseCase consulterMonOrganisation;

  public MonOrganisationController(ConsulterMonOrganisationUseCase consulterMonOrganisation) {
    this.consulterMonOrganisation = consulterMonOrganisation;
  }

  @GetMapping
  public Mono<MonOrganisationReponse> consulter(ContexteUtilisateur contexte) {
    return consulterMonOrganisation.consulter(contexte)
        .map(MonOrganisationReponse::depuis)
        .switchIfEmpty(Mono.error(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND, "Organisation introuvable dans le Kernel.")));
  }

  /** L'organisation et ses agences, le siège en premier. */
  public record MonOrganisationReponse(
      UUID id, String code, String nom, boolean active, List<AgenceReponse> agences) {

    static MonOrganisationReponse depuis(MonOrganisation lue) {
      return new MonOrganisationReponse(lue.organisation().id(), lue.organisation().code(),
          lue.organisation().nom(), lue.organisation().active(),
          lue.agences().stream()
              .sorted((a, b) -> Boolean.compare(b.siege(), a.siege()))
              .map(AgenceReponse::depuis)
              .toList());
    }
  }

  /** Une agence de l'organisation. */
  public record AgenceReponse(UUID id, String code, String nom, boolean active, boolean siege) {

    static AgenceReponse depuis(Agence agence) {
      return new AgenceReponse(
          agence.id(), agence.code(), agence.nom(), agence.active(), agence.siege());
    }
  }
}
