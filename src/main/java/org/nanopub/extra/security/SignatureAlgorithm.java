package org.nanopub.extra.security;

// See: https://docs.oracle.com/javase/8/docs/technotes/guides/security/StandardNames.html#Signature

import java.security.NoSuchAlgorithmException;

/**
 * Enumeration of the signature algorithms of nanopublications.
 */
public enum SignatureAlgorithm {
    /**
     * Rivest–Shamir–Adleman (RSA) algorithm.
     */
    RSA,
    /**
     * Digital Signature Algorithm (DSA). Retired for signing: no key is created and nothing
     * is signed with it any more. Signatures that were made with it are still read and checked.
     */
    DSA;

    /**
     * Whether keys are created and nanopublications signed with this algorithm.
     *
     * @return true for RSA only
     */
    public boolean isSupportedForSigning() {
        return this == RSA;
    }

    /**
     * Refuses an algorithm that is not used for signing any more.
     *
     * @throws NoSuchAlgorithmException if {@link #isSupportedForSigning()} is false
     */
    public void requireSupportedForSigning() throws NoSuchAlgorithmException {
        if (!isSupportedForSigning()) {
            throw new NoSuchAlgorithmException("Signing with " + name() + " is no longer supported; use RSA");
        }
    }

}
