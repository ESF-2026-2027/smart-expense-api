package com.yowyob.smartexpense.application.securite;

/**
 * L'utilisateur n'a pas la permission qu'exige l'action : l'API répond 403.
 *
 * <p>Levée par {@link ContexteUtilisateur#exiger(Permission)}, traduite par
 * {@code ApiExceptionHandler}.
 */
public class AccesRefuseException extends RuntimeException {

  private final Permission permission;

  public AccesRefuseException(Permission permission) {
    super("Action non autorisée : la permission " + permission.code() + " est requise.");
    this.permission = permission;
  }

  /** La permission qui manquait. */
  public Permission permission() {
    return permission;
  }
}
