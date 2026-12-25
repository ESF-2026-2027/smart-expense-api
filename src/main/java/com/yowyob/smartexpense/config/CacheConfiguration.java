package com.yowyob.smartexpense.config;

import com.yowyob.smartexpense.adapter.out.kernel.CacheKernel;
import java.time.Clock;
import java.time.Duration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;

/**
 * Cache Redis des lectures du Kernel (K4, P2) : voir {@link CacheKernel}.
 *
 * <p>Réglage : {@code smartexpense.cache.duree-kernel}, ou la variable
 * {@code SMARTEXPENSE_CACHE_DUREEKERNEL}, en durée ({@code 10m}, {@code PT10M}) ; {@code 0} coupe
 * le cache. Redis lui-même se règle par les variables {@code REDIS_*} du {@code .env}.
 */
@Configuration(proxyBeanMethods = false)
public class CacheConfiguration {

  private static final Logger LOGGER = LoggerFactory.getLogger(CacheConfiguration.class);

  @Bean
  CacheKernel cacheKernel(
      ObjectProvider<ReactiveStringRedisTemplate> redis,
      @Value("${smartexpense.cache.duree-kernel:PT10M}") Duration duree) {
    ReactiveStringRedisTemplate client = redis.getIfAvailable();
    if (client == null || duree.isZero() || duree.isNegative()) {
      LOGGER.info("Lectures du Kernel sans cache Redis.");
    } else {
      LOGGER.info("Lectures du Kernel gardées {} dans Redis.", duree);
    }
    return new CacheKernel(client, duree, Clock.systemUTC());
  }
}
