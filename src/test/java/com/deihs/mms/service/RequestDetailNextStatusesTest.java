package com.deihs.mms.service;

import com.deihs.mms.model.RequestDetail;
import com.deihs.mms.model.Role;
import com.deihs.mms.model.User;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RequestDetailNextStatusesTest {

    private final RequestDetailService service = new RequestDetailService(
            null, null, null, null, null, null, null);

    @Test
    void requesterCanConfirmOrReopenOwnCompletedRequest() {
        User staff = user(10, Role.STAFF);
        RequestDetail detail = completedRequest(10, 20);
        List<String> next = service.nextStatuses(detail, staff);
        assertTrue(next.contains(StatusFlow.CLOSED));
        assertTrue(next.contains(StatusFlow.IN_PROGRESS));
    }

    @Test
    void otherStaffCannotChangeCompletedRequest() {
        User staff = user(11, Role.STAFF);
        RequestDetail detail = completedRequest(10, 20);
        assertTrue(service.nextStatuses(detail, staff).isEmpty());
    }

    private static User user(int id, Role role) {
        return new User(id, "E"+id, "u"+id, "F", "L", "u"+id+"@d.deped.gov.ph", null,
                role, "Dept", true, null, null, "green", "comfortable", true, 0, null, false,
                false, null, null, null);
    }

    @Test
    void completedRequestCostIsLocked() {
        RequestDetail detail = completedRequest(10, 20);
        User admin = user(1, Role.ADMIN);
        assertFalse(service.canEditCost(detail, admin));
    }

    @Test
    void inProgressAssigneeCanEditCost() {
        User tech = user(20, Role.PERSONNEL);
        RequestDetail detail = request(10, 20, "IN_PROGRESS");
        assertTrue(service.canEditCost(detail, tech));
    }

    private static RequestDetail completedRequest(int requesterId, int assigneeId) {
        return new RequestDetail(1, "T-0001", "Title", "Desc", "MEDIUM", "COMPLETED",
                requesterId, "Req", assigneeId, "Tech", 1, "Cat", 1, "Fac", null, null,
                LocalDateTime.now(), null, LocalDateTime.now(), null, null, false, null, null, null);
    }

    private static RequestDetail request(int requesterId, int assigneeId, String status) {
        return new RequestDetail(1, "T-0001", "Title", "Desc", "MEDIUM", status,
                requesterId, "Req", assigneeId, "Tech", 1, "Cat", 1, "Fac", null, null,
                LocalDateTime.now(), null, null, null, null, false, null, null, null);
    }
}
