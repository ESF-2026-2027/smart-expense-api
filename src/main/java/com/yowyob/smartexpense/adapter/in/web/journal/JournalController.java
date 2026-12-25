package com.yowyob.smartexpense.adapter.in.web.journal;

import com.yowyob.smartexpense.application.port.in.ConsulterJournalUseCase;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * {@code GET /api/journal} : le journal des actions sensibles de son organisation, pour qui a la
 * permission {@code smartexpense.journal.lire} (ESF-177). Les autres reçoivent 403.
 */
@RestController
@RequestMapping("/api/journal")
public class JournalController {

  private final ConsulterJournalUseCase consulterJournal;

  public JournalController(ConsulterJournalUseCase consulterJournal) {
    this.consulterJournal = consulterJournal;
  }

  @GetMapping
  public Flux<EntreeJournalReponse> consulter(
      ContexteUtilisateur contexte,
      @RequestParam(required = false) String objetType,
      @RequestParam(required = false) String objetId,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "50") int taille) {
    return consulterJournal
        .consulter(contexte, new FiltreJournal(objetType, objetId, page, taille))
        .map(EntreeJournalReponse::depuis);
  }

  /** Une entrée, sans le tenant ni l'organisation : ce sont ceux de l'appelant. */
  public record EntreeJournalReponse(
      UUID id,
      Instant horodatage,
      String auteur,
      String action,
      String objetType,
      String objetId,
      String etatAvant,
      String etatApres,
      String motif,
      String sourceId,
      String correlationId) {

    static EntreeJournalReponse depuis(EntreeJournal e) {
      return new EntreeJournalReponse(e.id(), e.horodatage(), e.auteur(), e.action(),
          e.objetType(), e.objetId(), e.etatAvant(), e.etatApres(), e.motif(), e.sourceId(),
          e.correlationId());
    }
  }
}
