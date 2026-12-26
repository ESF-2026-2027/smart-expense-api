package com.yowyob.smartexpense.domain.model;

/** L'action est valable en soi, mais pas dans l'état actuel de l'objet : 409. */
public class ConflitException extends RuntimeException {

  public ConflitException(String message) {
    super(message);
  }
}
