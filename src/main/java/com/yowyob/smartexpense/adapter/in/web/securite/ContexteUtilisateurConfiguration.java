package com.yowyob.smartexpense.adapter.in.web.securite;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.reactive.result.method.annotation.ArgumentResolverConfigurer;

/** Rend le {@link ContexteUtilisateurResolver} disponible à tous les contrôleurs. */
@Configuration(proxyBeanMethods = false)
public class ContexteUtilisateurConfiguration implements WebFluxConfigurer {

  @Override
  public void configureArgumentResolvers(ArgumentResolverConfigurer configurer) {
    configurer.addCustomResolver(new ContexteUtilisateurResolver());
  }
}
