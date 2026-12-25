package com.yowyob.smartexpense.application.port.out.kernel;

import java.util.UUID;

/**
 * Ce que SmartExpense retient d'une organisation du Kernel.
 *
 * @param id l'organisation
 * @param code son code dans le Kernel
 * @param nom le nom à afficher
 * @param active vrai si l'organisation est active
 */
public record Organisation(UUID id, String code, String nom, boolean active) {
}
