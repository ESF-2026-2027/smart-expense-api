package com.yowyob.smartexpense.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation OpenAPI de l'API (P2).
 *
 * <p>Fait : le schéma d'authentification Bearer, exigé par chaque opération. Swagger UI propose
 * alors « Authorize » pour coller un jeton du Kernel ; en profil {@code jeton-fictif}, une requête
 * locale passe sans jeton.
 *
 * <p>Reste à faire : l'adresse du serveur derrière Traefik et le format d'erreur
 * {@code application/problem+json}. Le contrat publié sur {@code /v3/api-docs} sert à générer le
 * client TypeScript du front.
 */
@Configuration(proxyBeanMethods = false)
@OpenAPIDefinition(security = @SecurityRequirement(name = OpenApiConfiguration.JETON))
@SecurityScheme(
    name = OpenApiConfiguration.JETON,
    type = SecuritySchemeType.HTTP,
    scheme = "bearer",
    bearerFormat = "JWT",
    description = "Jeton d'accès du Kernel (Yowyob One ID), sans le préfixe « Bearer ».")
public class OpenApiConfiguration {

  static final String JETON = "jeton";
}
