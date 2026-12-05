package com.deihs.mms.model;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class UserSecurityFieldsTest {
    @Test void exposesSecurityFields() {
        LocalDateTime lock = LocalDateTime.now().plusMinutes(15);
        User u = new User(1,"E1","u","F","L","e@e.com","",Role.STAFF,"Dept",true,null,null,"green","comfortable",true,3,lock,true,false,null,null,null);
        assertEquals(3, u.failedAttempts());
        assertEquals(lock, u.lockedUntil());
        assertTrue(u.mustChangePassword());
    }
}
