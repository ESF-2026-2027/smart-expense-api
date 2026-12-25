package com.yowyob.smartexpense.application.port.in;

import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * Consulter l'organisation de travail et ses agences, lues au Kernel : par exemple pour l'en-tête
 * du front ou le choix de l'agence d'une dépense.
 */
public interface ConsulterMonOrganisationUseCase {

  /** Sans permission particulière : tout membre voit son organisation. Vide si inconnue. */
  Mono<MonOrganisation> consulter(ContexteUtilisateur contexte);

  /** L'organisation et ses agences. */
  record MonOrganisation(Organisation organisation, List<Agence> agences) {

    public MonOrganisation {
      agences = agences == null ? List.of() : List.copyOf(agences);
    }
  }
}
