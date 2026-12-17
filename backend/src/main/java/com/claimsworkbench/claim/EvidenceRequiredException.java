package com.claimsworkbench.claim;

/** A rejected claim is being reopened with no document uploaded since the rejection. Maps to 422 EVIDENCE_REQUIRED. */
public class EvidenceRequiredException extends RuntimeException {

    public EvidenceRequiredException() {
        super("Upload a document with the new evidence before reopening this rejected claim.");
    }
}
