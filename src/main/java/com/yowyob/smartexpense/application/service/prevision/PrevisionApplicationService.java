package com.yowyob.smartexpense.application.service.prevision;

import com.yowyob.smartexpense.application.erreur.IntrouvableException;
import com.yowyob.smartexpense.application.port.in.prevision.GererPrevisionsUseCase;
import com.yowyob.smartexpense.application.port.in.prevision.PrevisionCommande;
import com.yowyob.smartexpense.application.port.in.prevision.RealiserPrevisionUseCase;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import com.yowyob.smartexpense.application.port.out.prevision.PrevisionRepositoryPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import com.yowyob.smartexpense.domain.model.prevision.Prevision;
import com.yowyob.smartexpense.domain.model.prevision.StatutPrevision;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Chaque changement laisse une entrée dans le journal des actions sensibles, écrite dans la même
 * transaction : si le journal échoue, la prévision ne change pas.
 */
@Service
public class PrevisionApplicationService
    implements GererPrevisionsUseCase, RealiserPrevisionUseCase {

  /** Le serveur peut tourner en UTC : « aujourd'hui » est celui des utilisateurs. */
  public static final ZoneId FUSEAU = ZoneId.of("Africa/Douala");

  private static final String OBJET = "prevision";

  private final PrevisionRepositoryPort previsions;
  private final JournalPort journal;

  public PrevisionApplicationService(PrevisionRepositoryPort previsions, JournalPort journal) {
    this.previsions = previsions;
    this.journal = journal;
  }

  @Override
  public Flux<Prevision> lister(
      ContexteUtilisateur ctx, StatutPrevision statut, int page, int taille) {
    return Flux.defer(() -> {
      ctx.exiger(Permission.BUDGET_LIRE);
      return previsions.lister(ctx.tenantId(), ctx.organisationId(), statut, page, taille);
    });
  }

  @Override
  @Transactional
  public Mono<Prevision> creer(ContexteUtilisateur ctx, PrevisionCommande commande) {
    return Mono.defer(() -> {
      ctx.exiger(Permission.BUDGET_GERER);
      return previsions.enregistrer(Prevision.creer(
          ctx.tenantId(),
          ctx.organisationId(),
          ctx.utilisateurId(),
          commande.categorie(),
          commande.libelle(),
          commande.montant(),
          commande.datePrevue(),
          LocalDate.now(FUSEAU)))
          .flatMap(creee -> tracer(EntreeJournal.par(ctx)
              .action("prevision.creee")
              .etats(null, creee.statut().name()), creee));
    });
  }

  @Override
  @Transactional
  public Mono<Prevision> modifier(ContexteUtilisateur ctx, UUID id, PrevisionCommande commande) {
    return Mono.defer(() -> {
      ctx.exiger(Permission.BUDGET_GERER);
      return changer(ctx, id, prevision -> prevision.modifier(
          commande.categorie(),
          commande.libelle(),
          commande.montant(),
          commande.datePrevue(),
          LocalDate.now(FUSEAU)),
          // Le statut ne bouge pas : l'entrée garde le contenu, avant et après.
          (avant, apres) -> EntreeJournal.par(ctx)
              .action("prevision.modifiee")
              .etats(contenu(avant), contenu(apres)));
    });
  }

  @Override
  @Transactional
  public Mono<Prevision> annuler(ContexteUtilisateur ctx, UUID id) {
    return Mono.defer(() -> {
      ctx.exiger(Permission.BUDGET_GERER);
      return changer(ctx, id, Prevision::annuler, (avant, apres) -> EntreeJournal.par(ctx)
          .action("prevision.annulee")
          .etats(avant.statut().name(), apres.statut().name()));
    });
  }

  @Override
  @Transactional
  public Mono<Prevision> realiser(ContexteUtilisateur ctx, UUID previsionId, UUID depenseId) {
    return changer(ctx, previsionId, prevision -> prevision.realiser(depenseId),
        (avant, apres) -> EntreeJournal.par(ctx)
            .action("prevision.realisee")
            .etats(avant.statut().name(), apres.statut().name())
            .source(depenseId.toString()));
  }

  private Mono<Prevision> changer(
      ContexteUtilisateur ctx,
      UUID id,
      UnaryOperator<Prevision> changement,
      BiFunction<Prevision, Prevision, EntreeJournal.Redaction> trace) {
    return previsions.trouver(ctx.tenantId(), ctx.organisationId(), id)
        .switchIfEmpty(Mono.error(() -> new IntrouvableException("Prévision introuvable.")))
        .flatMap(avant -> previsions.enregistrer(changement.apply(avant))
            .flatMap(apres -> tracer(trace.apply(avant, apres), apres)));
  }

  private Mono<Prevision> tracer(EntreeJournal.Redaction entree, Prevision prevision) {
    return journal.enregistrer(entree.objet(OBJET, prevision.id()).construire())
        .thenReturn(prevision);
  }

  private static String contenu(Prevision p) {
    return "categorie=" + p.categorie() + ", libelle=" + p.libelle()
        + ", montant=" + p.montant().toPlainString() + ", datePrevue=" + p.datePrevue();
  }
}
