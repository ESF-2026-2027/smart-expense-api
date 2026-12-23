package com.yowyob.smartexpense.application.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ContexteUtilisateurTest {

  private static final UUID TENANT = UUID.randomUUID();
  private static final UUID ORGANISATION = UUID.randomUUID();

  @Test
  void possedeLesPermissionsDuJeton() {
    ContexteUtilisateur contexte =
        new ContexteUtilisateur("u-1", TENANT, ORGANISATION, null, Set.of("depense.valider"));

    assertThat(contexte.possede("depense.valider")).isTrue();
    assertThat(contexte.possede("budget.modifier")).isFalse();
    assertThat(contexte.possede(null)).isFalse();
  }

  @Test
  void garderUneCopieDesPermissions() {
    Set<String> permissions = new HashSet<>(Set.of("depense.valider"));
    ContexteUtilisateur contexte =
        new ContexteUtilisateur("u-1", TENANT, ORGANISATION, null, permissions);

    permissions.add("budget.modifier");

    assertThat(contexte.permissions()).containsExactly("depense.valider");
  }

  @Test
  void sansPermissionsDonnerUnEnsembleVide() {
    ContexteUtilisateur contexte = new ContexteUtilisateur("u-1", TENANT, ORGANISATION, null, null);

    assertThat(contexte.permissions()).isEmpty();
  }

  @Test
  void exigerUtilisateurTenantEtOrganisation() {
    assertThatThrownBy(() -> new ContexteUtilisateur(" ", TENANT, ORGANISATION, null, Set.of()))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new ContexteUtilisateur("u-1", null, ORGANISATION, null, Set.of()))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new ContexteUtilisateur("u-1", TENANT, null, null, Set.of()))
        .isInstanceOf(NullPointerException.class);
  }
}
