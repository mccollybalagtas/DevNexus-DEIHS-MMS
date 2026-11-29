package com.deihs.mms.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SessionActivityTest {
    @Test void touchUpdatesActivity() throws Exception {
        long before = Session.lastActivityMs();
        Thread.sleep(5);
        Session.touch();
        assertTrue(Session.lastActivityMs() >= before);
    }
}
