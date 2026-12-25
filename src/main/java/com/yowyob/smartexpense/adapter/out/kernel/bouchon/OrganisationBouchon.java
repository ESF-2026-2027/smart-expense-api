package com.yowyob.smartexpense.adapter.out.kernel.bouchon;

import com.yowyob.smartexpense.application.port.out.kernel.Agence;
import com.yowyob.smartexpense.application.port.out.kernel.Organisation;
import com.yowyob.smartexpense.application.port.out.kernel.OrganisationPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.List;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * {@link OrganisationPort} sans le Kernel, pour le profil {@code bouchon} : l'organisation du
 * contexte, nommée « Organisation d'essai », et deux agences fixes.
 *
 * <p>Lancement : {@code SPRING_PROFILES_ACTIVE=local,bouchon}, ou
 * {@code local,jeton-fictif,bouchon} pour travailler sans jeton ni Kernel.
 */
@Component
@Profile("bouchon")
public class OrganisationBouchon implements OrganisationPort {

  /** Le siège d'essai. */
  public static final UUID SIEGE = UUID.fromString("33333333-3333-3333-3333-333333333301");

  /** Une agence d'essai, autre que le siège. */
  public static final UUID AGENCE = UUID.fromString("33333333-3333-3333-3333-333333333302");

  private static final List<Agence> AGENCES = List.of(
      new Agence(SIEGE, "SIEGE", "Siège (essai)", true, true),
      new Agence(AGENCE, "AGENCE-1", "Agence d'essai", true, false));

  @Override
  public Mono<Organisation> organisation(ContexteUtilisateur contexte) {
    return Mono.just(new Organisation(
        contexte.organisationId(), "ESSAI", "Organisation d'essai", true));
  }

  @Override
  public Flux<Agence> agences(ContexteUtilisateur contexte) {
    return Flux.fromIterable(AGENCES);
  }
}
