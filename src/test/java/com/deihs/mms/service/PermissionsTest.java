package com.deihs.mms.service;

import com.deihs.mms.model.Role;
import com.deihs.mms.model.User;
import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class PermissionsTest {
    private User user(Role role) {
        return new User(1,"E1","u","F","L","e@e.com","",role,"Dept",true,null,null,"green","comfortable",true,0,null,false,false,null,null,null);
    }
    @Test void staffCanCreateRequest() {
        assertTrue(Permissions.canCreateRequest(user(Role.STAFF)));
        assertTrue(Permissions.canCreateRequest(user(Role.ADMIN)));
        assertFalse(Permissions.canCreateRequest(user(Role.PERSONNEL)));
    }
}
