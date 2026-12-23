package com.yowyob.smartexpense.adapter.out.kernel;

import com.yowyob.smartexpense.application.port.out.kernel.NotificationPort;

/**
 * {@link NotificationPort} sur le vrai Kernel (K4, P2).
 *
 * <p>Squelette, pas encore un bean. À faire pour chaque méthode du port :
 *
 * <ul>
 *   <li>appeler le Kernel par {@link NotificationKernelClient} ;
 *   <li>retirer l'enveloppe {@code {success, data}} et rendre des objets typés ;
 *   <li>traiter le 401 à part : clé absente ou fausse, ou application pas encore validée ;
 *   <li>prendre le tenant dans le {@code ContexteUtilisateur}, et non dans le
 *       {@code X-Tenant-Id} fixe de {@link KernelWebClientConfiguration}.
 * </ul>
 *
 * <p>Puis annoter la classe {@code @Component @Profile("!bouchon")}.
 */
public class NotificationKernelAdapter implements NotificationPort {
}
