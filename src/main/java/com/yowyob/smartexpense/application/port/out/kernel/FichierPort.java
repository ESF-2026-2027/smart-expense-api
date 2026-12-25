package com.yowyob.smartexpense.application.port.out.kernel;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.UUID;
import reactor.core.publisher.Mono;

/**
 * Ce que SmartExpense demande au service File du Kernel (K4, P2) : déposer et relire les
 * justificatifs des dépenses. Les octets restent dans le Kernel ; SmartExpense ne garde que
 * l'identifiant du fichier, avec la dépense.
 *
 * <p>Deux implémentations : {@code FichierKernelAdapter} pour le vrai Kernel et
 * {@code FichierBouchon} pour le profil {@code bouchon}.
 */
public interface FichierPort {

  /** Dépose un fichier privé dans l'organisation du contexte. */
  Mono<FichierDepose> deposer(ContexteUtilisateur contexte, FichierAEnvoyer fichier);

  /**
   * Un lien de téléchargement à durée limitée, à donner au navigateur. Le lien ne se garde pas :
   * on en redemande un à chaque affichage.
   */
  Mono<String> lienTemporaire(ContexteUtilisateur contexte, UUID fichierId);
}
