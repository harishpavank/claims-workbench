package com.claimsworkbench.message;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Stands in for a real mail system (real email is out of scope, DESIGN.md section 2).
 * A repairer name containing "FAIL" makes every attempt fail, to show retries and the FAILED state.
 */
@Component
public class SimulatedMessageSender implements MessageSender {

    private static final Logger log = LoggerFactory.getLogger(SimulatedMessageSender.class);

    @Override
    public void send(RepairerMessage message) {
        if (message.getRepairerName().contains("FAIL")) {
            throw new MessageSendException("Simulated delivery failure to " + message.getRepairerName());
        }
        log.info("Simulated send of message {} to {}", message.getId(), message.getRepairerName());
    }
}
