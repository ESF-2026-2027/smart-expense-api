package com.yowyob.smartexpense.domain.model.prevision;

/** Une prévision naît PREVUE ; REALISEE et ANNULEE sont définitifs. Seule PREVUE pèse sur le budget. */
public enum StatutPrevision {
  PREVUE,
  REALISEE,
  ANNULEE
}
