package com.yowyob.smartexpense.adapter.in.web.securite;

import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * {@code GET /api/moi} : ce que le backend comprend du jeton reçu.
 *
 * <p>Le front s'en sert pour afficher ou masquer une action selon les permissions ; le serveur
 * refuse de toute façon une action non permise. P1 s'en sert pour confirmer les noms des champs
 * sur un vrai jeton : si l'organisation n'est pas trouvée, le 403 liste les champs du jeton.
 */
@RestController
@RequestMapping("/api/moi")
public class MoiController {

  @GetMapping
  public Mono<MoiReponse> moi(ContexteUtilisateur contexte) {
    return Mono.just(MoiReponse.depuis(contexte));
  }

  /** L'utilisateur, son contexte de travail et ses permissions, triées. */
  public record MoiReponse(
      String utilisateurId,
      UUID tenantId,
      UUID organisationId,
      UUID agenceId,
      List<String> permissions) {

    static MoiReponse depuis(ContexteUtilisateur contexte) {
      return new MoiReponse(contexte.utilisateurId(), contexte.tenantId(),
          contexte.organisationId(), contexte.agenceId(),
          contexte.permissions().stream().sorted().toList());
    }
  }
}
