package com.deihs.mms.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceSecurityTest {
    @Test void passwordChangeRequiredIsAuthException() {
        AuthService.PasswordChangeRequiredException ex =
                new AuthService.PasswordChangeRequiredException(null);
        assertTrue(ex instanceof AuthException);
    }
    @Test void lockoutConstantsConfigured() {
        assertEquals(5, AuthService.MAX_FAILED_ATTEMPTS);
        assertEquals(15, AuthService.LOCK_MINUTES);
    }
}
