package com.yowyob.smartexpense.application.port.in;

import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import reactor.core.publisher.Flux;

/** Consulter le journal des actions sensibles de son organisation (ESF-177). */
public interface ConsulterJournalUseCase {

  /** Exige {@code JOURNAL_LIRE} ; ne rend que les entrées de l'organisation du contexte. */
  Flux<EntreeJournal> consulter(ContexteUtilisateur contexte, FiltreJournal filtre);
}
