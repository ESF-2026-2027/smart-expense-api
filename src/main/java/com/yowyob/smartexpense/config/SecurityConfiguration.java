package com.yowyob.smartexpense.config;

/**
 * Sécurité de l'API (K3, P1).
 *
 * <p>Squelette : aucune règle n'est encore appliquée et l'API reste ouverte. À faire :
 *
 * <ol>
 *   <li>ajouter {@code spring-boot-starter-security-oauth2-resource-server}, nom du starter dans
 *       Spring Boot 4, et son pendant {@code -test} dans {@code pom.xml} ;
 *   <li>annoter la classe {@code @Configuration @EnableWebFluxSecurity} et déclarer une
 *       {@code SecurityWebFilterChain} : jeton exigé sur {@code /api/**} ;
 *       {@code /actuator/health/**}, {@code /v3/api-docs/**} et Swagger restent ouverts ;
 *   <li>vérifier la signature avec les clés publiées par le Kernel
 *       ({@code https://kernel-core-dev.yowyob.com/.well-known/jwks.json} en dev), et l'émetteur
 *       {@code kernel-core} : la découverte par {@code issuer-uri} seule échouerait ;
 *   <li>tester avec des jetons simulés ({@code mockJwt()}) dans WebTestClient.
 * </ol>
 */
final class SecurityConfiguration {

  private SecurityConfiguration() {
  }
}
