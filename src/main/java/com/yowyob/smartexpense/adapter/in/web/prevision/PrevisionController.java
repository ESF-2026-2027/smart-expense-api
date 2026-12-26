package com.yowyob.smartexpense.adapter.in.web.prevision;

import com.yowyob.smartexpense.application.port.in.prevision.GererPrevisionsUseCase;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/previsions")
@Tag(name = "Prévisions", description = "Dépenses prévisionnelles (S7)")
public class PrevisionController {

  private static final int TAILLE_MAXIMALE = 100;

  private final GererPrevisionsUseCase previsions;

  public PrevisionController(GererPrevisionsUseCase previsions) {
    this.previsions = previsions;
  }

  @GetMapping
  @Operation(summary = "Lister les prévisions de l'organisation, par date")
  Flux<PrevisionReponse> lister(
      @Parameter(hidden = true) ContexteUtilisateur ctx,
      @RequestParam(required = false) StatutPrevision statut,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int taille) {
    if (page < 0 || taille < 1 || taille > TAILLE_MAXIMALE) {
      return Flux.error(new IllegalArgumentException(
          "page commence à 0 et taille va de 1 à " + TAILLE_MAXIMALE + "."));
    }
    return previsions.lister(ctx, statut, page, taille).map(PrevisionReponse::depuis);
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Enregistrer une dépense prévue")
  Mono<PrevisionReponse> creer(
      @Parameter(hidden = true) ContexteUtilisateur ctx, @RequestBody PrevisionRequete requete) {
    return previsions.creer(ctx, requete.versCommande()).map(PrevisionReponse::depuis);
  }

  @PutMapping("/{id}")
  @Operation(summary = "Modifier une prévision ni réalisée ni annulée")
  Mono<PrevisionReponse> modifier(
      @Parameter(hidden = true) ContexteUtilisateur ctx,
      @PathVariable UUID id,
      @RequestBody PrevisionRequete requete) {
    return previsions.modifier(ctx, id, requete.versCommande()).map(PrevisionReponse::depuis);
  }

  @PostMapping("/{id}/annulation")
  @Operation(summary = "Annuler une prévision : elle ne pèse plus sur le budget")
  Mono<PrevisionReponse> annuler(
      @Parameter(hidden = true) ContexteUtilisateur ctx, @PathVariable UUID id) {
    return previsions.annuler(ctx, id).map(PrevisionReponse::depuis);
  }
}
