package com.yowyob.smartexpense.adapter.in.web.budget;

import com.yowyob.smartexpense.application.port.in.budget.ConsulterSituationUseCase;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/budgets")
@Profile("bouchon")
@Tag(name = "Situation des budgets")
public class BudgetDisponibleController {

  private final ConsulterSituationUseCase situations;

  public BudgetDisponibleController(ConsulterSituationUseCase situations) {
    this.situations = situations;
  }

  @GetMapping("/situations")
  @Operation(summary = "Situation des budgets en cours, prévisions comprises")
  Flux<SituationReponse> situations(@Parameter(hidden = true) ContexteUtilisateur ctx) {
    return situations.situations(ctx).map(SituationReponse::depuis);
  }

  @GetMapping("/disponible")
  @Operation(summary = "Pour l'eShop : ce montant tient-il dans le budget ? Informe sans bloquer.")
  Mono<BudgetDisponibleReponse> disponible(
      @Parameter(hidden = true) ContexteUtilisateur ctx,
      @RequestParam String categorie,
      @RequestParam BigDecimal montant) {
    if (montant.signum() <= 0) {
      return Mono.error(new IllegalArgumentException("Le montant doit être positif."));
    }
    return situations.situation(ctx, categorie)
        .map(situation -> BudgetDisponibleReponse.depuis(situation, montant))
        .defaultIfEmpty(BudgetDisponibleReponse.sansBudget(categorie));
  }
}
