package com.speclint.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Runs the scheduled clean-up. Tests turn it off, so it doesn't use their clock in the background. */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "speclint.scheduling.enabled", matchIfMissing = true)
public class SchedulingConfig {

}
