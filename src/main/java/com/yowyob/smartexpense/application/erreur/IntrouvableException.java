package com.yowyob.smartexpense.application.erreur;

/**
 * Objet absent, ou qui appartient à une autre organisation : 404 dans les deux cas, pour ne pas
 * révéler son existence.
 */
public class IntrouvableException extends RuntimeException {

  public IntrouvableException(String message) {
    super(message);
  }
}
