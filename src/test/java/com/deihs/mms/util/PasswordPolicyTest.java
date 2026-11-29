package com.deihs.mms.util;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {
    @Test void rejectsNumericOnlyUsername() {
        assertNotNull(PasswordPolicy.usernameError("12345"));
    }
    @Test void acceptsValidUsername() {
        assertNull(PasswordPolicy.usernameError("jdelacruz"));
        assertNull(PasswordPolicy.usernameError("A_1-2.b"));
    }
    @Test void rejectsOverlongPassword() {
        String longPw = "Aa1!" + "a".repeat(61);
        assertNotNull(PasswordPolicy.passwordError(longPw));
    }
    @Test void acceptsStrongPassword() {
        assertNull(PasswordPolicy.passwordError("Str0ng!Pass"));
    }
}
