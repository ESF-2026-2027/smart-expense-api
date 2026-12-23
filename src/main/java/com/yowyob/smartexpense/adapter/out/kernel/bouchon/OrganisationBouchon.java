package com.yowyob.smartexpense.adapter.out.kernel.bouchon;

import com.yowyob.smartexpense.application.port.out.kernel.OrganisationPort;

/**
 * {@link OrganisationPort} sans le Kernel : des réponses fixes, pour travailler et tester tant
 * que la ClientApplication n'est pas validée (K1, P1).
 *
 * <p>Squelette. À faire : implémenter chaque méthode du port avec des données d'essai, puis
 * annoter la classe {@code @Component @Profile("bouchon")}. Le backend se lance alors avec
 * {@code SPRING_PROFILES_ACTIVE=local,bouchon}.
 */
public class OrganisationBouchon implements OrganisationPort {
}
