package com.claimsworkbench.message;

/** Delivers a message to a repairer. Throws if delivery fails. */
public interface MessageSender {

    void send(RepairerMessage message);
}
