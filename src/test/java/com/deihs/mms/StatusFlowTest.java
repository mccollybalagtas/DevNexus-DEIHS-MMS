package com.deihs.mms;

import com.deihs.mms.service.StatusFlow;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StatusFlowTest {

    @Test
    void completedCanBeClosedOrReopenedByManager() {
        List<String> allowed = StatusFlow.allowed(StatusFlow.COMPLETED, false);
        assertTrue(allowed.contains(StatusFlow.CLOSED));
        assertTrue(allowed.contains(StatusFlow.IN_PROGRESS));
    }

    @Test
    void terminalStatusesHaveNoTransitions() {
        assertTrue(StatusFlow.allowed(StatusFlow.CLOSED, false).isEmpty());
        assertTrue(StatusFlow.allowed(StatusFlow.REJECTED, false).isEmpty());
        assertTrue(StatusFlow.allowed(StatusFlow.CANCELLED, false).isEmpty());
    }

    @Test
    void personnelCannotMoveCompleted() {
        assertTrue(StatusFlow.allowed(StatusFlow.COMPLETED, true).isEmpty());
    }
}
