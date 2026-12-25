package com.yowyob.smartexpense.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties({KernelClientProperties.class, ProprietesSecurite.class})
public class ApplicationConfiguration {
}
