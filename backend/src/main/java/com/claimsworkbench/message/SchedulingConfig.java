package com.claimsworkbench.message;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Turns on the background sender. Tests turn it off and call MessageDispatcher themselves. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.messages.scheduling-enabled", havingValue = "true", matchIfMissing = true)
class SchedulingConfig {
}
