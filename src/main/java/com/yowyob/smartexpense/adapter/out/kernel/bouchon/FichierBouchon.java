package com.yowyob.smartexpense.adapter.out.kernel.bouchon;

import com.yowyob.smartexpense.adapter.in.web.KernelApiException;
import com.yowyob.smartexpense.application.port.out.kernel.FichierAEnvoyer;
import com.yowyob.smartexpense.application.port.out.kernel.FichierDepose;
import com.yowyob.smartexpense.application.port.out.kernel.FichierPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * {@link FichierPort} sans le Kernel, pour le profil {@code bouchon} : les fichiers restent en
 * mémoire le temps du lancement, et les liens pointent vers {@code https://bouchon.invalid}, une
 * adresse qui ne répond jamais.
 *
 * <p>Comme le Kernel, un fichier d'une autre organisation est introuvable (404).
 */
@Component
@Profile("bouchon")
public class FichierBouchon implements FichierPort {

  /** Début des liens rendus par {@link #lienTemporaire}. */
  public static final String ADRESSE = "https://bouchon.invalid/fichiers/";

  private final Map<UUID, Depot> depots = new ConcurrentHashMap<>();

  @Override
  public Mono<FichierDepose> deposer(ContexteUtilisateur contexte, FichierAEnvoyer fichier) {
    return Mono.fromSupplier(() -> {
      FichierDepose depose = new FichierDepose(UUID.randomUUID(), fichier.nom(),
          fichier.typeContenu(), fichier.contenu().length, null);
      depots.put(depose.id(), new Depot(contexte.tenantId(), contexte.organisationId(), depose));
      return depose;
    });
  }

  @Override
  public Mono<String> lienTemporaire(ContexteUtilisateur contexte, UUID fichierId) {
    return Mono.defer(() -> {
      Depot depot = depots.get(fichierId);
      if (depot == null || !depot.tenantId().equals(contexte.tenantId())
          || !depot.organisationId().equals(contexte.organisationId())) {
        return Mono.error(new KernelApiException(404, "Fichier inconnu du bouchon"));
      }
      return Mono.just(ADRESSE + fichierId);
    });
  }

  private record Depot(UUID tenantId, UUID organisationId, FichierDepose fichier) {
  }
}
