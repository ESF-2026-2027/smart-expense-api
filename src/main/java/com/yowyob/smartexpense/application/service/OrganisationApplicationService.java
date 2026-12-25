package com.yowyob.smartexpense.application.service;

import com.yowyob.smartexpense.application.port.in.ConsulterMonOrganisationUseCase;
import com.yowyob.smartexpense.application.port.out.kernel.OrganisationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class OrganisationApplicationService implements ConsulterMonOrganisationUseCase {

  private final OrganisationPort organisations;

  public OrganisationApplicationService(OrganisationPort organisations) {
    this.organisations = organisations;
  }

  @Override
  public Mono<MonOrganisation> consulter(ContexteUtilisateur contexte) {
    // Les deux lectures partent en même temps.
    return Mono.zip(organisations.organisation(contexte),
            organisations.agences(contexte).collectList())
        .map(lues -> new MonOrganisation(lues.getT1(), lues.getT2()));
  }
}
