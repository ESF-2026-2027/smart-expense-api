package com.yowyob.smartexpense.application.service;

import com.yowyob.smartexpense.application.port.in.ConsulterJournalUseCase;
import com.yowyob.smartexpense.application.port.out.EntreeJournal;
import com.yowyob.smartexpense.application.port.out.FiltreJournal;
import com.yowyob.smartexpense.application.port.out.JournalPort;
import com.yowyob.smartexpense.application.securite.ContexteUtilisateur;
import com.yowyob.smartexpense.application.securite.Permission;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

@Service
public class JournalApplicationService implements ConsulterJournalUseCase {

  private final JournalPort journal;

  public JournalApplicationService(JournalPort journal) {
    this.journal = journal;
  }

  @Override
  public Flux<EntreeJournal> consulter(ContexteUtilisateur contexte, FiltreJournal filtre) {
    contexte.exiger(Permission.JOURNAL_LIRE);
    return journal.lister(contexte.tenantId(), contexte.organisationId(), filtre);
  }
}
