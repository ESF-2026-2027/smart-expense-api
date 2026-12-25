package com.yowyob.smartexpense.application.port.out.kernel;

import java.util.UUID;

/**
 * Ce que SmartExpense retient d'une agence d'une organisation.
 *
 * @param id l'agence
 * @param code son code dans le Kernel
 * @param nom le nom à afficher
 * @param active vrai si l'agence est active
 * @param siege vrai pour le siège de l'organisation
 */
public record Agence(UUID id, String code, String nom, boolean active, boolean siege) {
}
