package com.yowyob.smartexpense.application.port.out.kernel;

import java.util.UUID;

/**
 * Un fichier gardé par le Kernel. SmartExpense n'en garde que l'identifiant, avec la dépense.
 *
 * @param id l'identifiant du fichier dans le Kernel
 * @param nom son nom
 * @param typeContenu son type MIME
 * @param taille sa taille en octets
 * @param statutAnalyse où en est l'analyse du Kernel (antivirus, quarantaine), ou {@code null}
 */
public record FichierDepose(UUID id, String nom, String typeContenu, long taille, String statutAnalyse) {
}
