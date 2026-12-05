package com.deihs.mms.service;

import com.deihs.mms.model.Role;
import com.deihs.mms.model.User;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RequestServicePermissionTest {
    private User user(Role role) {
        return new User(1,"E1","u","F","L","e@e.com","",role,"Dept",true,null,null,"green","comfortable",true,0,null,false,false,null,null,null);
    }
    @Test void personnelCannotSubmitRequest() {
        RequestService svc = new RequestService();
        ValidationException ex = assertThrows(ValidationException.class, () -> svc.submit(null, user(Role.PERSONNEL)));
        assertTrue(ex.getMessage().toLowerCase().contains("permission"));
    }
}
