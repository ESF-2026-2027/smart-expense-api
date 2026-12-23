package com.yowyob.smartexpense.application.securite;

/**
 * Matrice des permissions de SmartExpense (P2).
 *
 * <p>Squelette : une constante par action protégée, avec le code que le Kernel place dans le
 * jeton, par exemple {@code VALIDER_DEPENSE("<code du Kernel>")}. La première version est
 * attendue au sprint 0.
 *
 * <p>Le service d'un cas d'utilisation vérifie la permission avec
 * {@link ContexteUtilisateur#possede(String)} ; un refus répond 403.
 */
public enum Permission {
}
