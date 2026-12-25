package com.yowyob.smartexpense.application.securite;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Le catalogue soumis au Kernel et l'énumération {@link Permission} doivent annoncer les mêmes
 * codes : sinon le Kernel accorderait des permissions que le code ne vérifie jamais, ou le code en
 * exigerait que personne ne peut recevoir.
 */
class CataloguePermissionsTest {

  private static final Path CATALOGUE = Path.of("docs", "kernel", "catalogue-permissions.json");

  private final JsonNode catalogue = JsonMapper.shared().readTree(CATALOGUE);

  @Test
  void annoncerExactementLesPermissionsDuCode() {
    Set<String> duCode = Arrays.stream(Permission.values())
        .map(Permission::code)
        .collect(Collectors.toSet());
    Set<String> duCatalogue = catalogue.path("permissions").valueStream()
        .map(permission -> permission.path("code").asString())
        .collect(Collectors.toSet());

    assertThat(duCatalogue).containsExactlyInAnyOrderElementsOf(duCode);
  }

  @Test
  void nommerChaquePermissionEtLaPlateforme() {
    assertThat(catalogue.path("platformCode").asString()).isNotBlank();
    assertThat(catalogue.path("platformName").asString()).isNotBlank();
    catalogue.path("permissions").valueStream().forEach(permission ->
        assertThat(permission.path("name").asString())
            .as("nom de %s", permission.path("code").asString())
            .isNotBlank());
  }

  @Test
  void composerLesRolesDePermissionsDuCatalogue() {
    Set<String> codes = Arrays.stream(Permission.values())
        .map(Permission::code)
        .collect(Collectors.toSet());

    assertThat(catalogue.path("roles").valueStream()).isNotEmpty();
    catalogue.path("roles").valueStream().forEach(role ->
        assertThat(role.path("permissions").valueStream().map(JsonNode::asString))
            .as("permissions du rôle %s", role.path("code").asString())
            .isNotEmpty()
            .allMatch(codes::contains));
  }
}
