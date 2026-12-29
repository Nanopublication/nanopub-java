package org.nanopub.extra.security;

import org.junit.jupiter.api.Test;

import java.security.NoSuchAlgorithmException;

import static org.junit.jupiter.api.Assertions.*;

class SignatureAlgorithmTest {

    @Test
    void onlyRsaIsSupportedForSigning() {
        assertTrue(SignatureAlgorithm.RSA.isSupportedForSigning());
        assertFalse(SignatureAlgorithm.DSA.isSupportedForSigning());
    }

    @Test
    void requireSupportedForSigningPassesRsa() {
        assertDoesNotThrow(SignatureAlgorithm.RSA::requireSupportedForSigning);
    }

    @Test
    void requireSupportedForSigningRefusesDsa() {
        NoSuchAlgorithmException ex = assertThrows(NoSuchAlgorithmException.class, SignatureAlgorithm.DSA::requireSupportedForSigning);
        assertEquals("Signing with DSA is no longer supported; use RSA", ex.getMessage());
    }

}
