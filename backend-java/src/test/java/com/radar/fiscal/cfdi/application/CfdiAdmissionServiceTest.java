package com.radar.fiscal.cfdi.application;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CfdiAdmissionServiceTest {
    @Test
    void rejectsSecondConcurrentRequestForSameIdentity() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.10");
        CfdiAdmissionService service = new CfdiAdmissionService(4, 1, 10,
            Duration.ofMinutes(1), Duration.ofSeconds(60), request);

        CfdiAdmissionService.Permit permit = service.acquire();
        CfdiAdmissionService.CfdiAdmissionRejectedException ex = assertThrows(
            CfdiAdmissionService.CfdiAdmissionRejectedException.class, service::acquire);

        assertEquals(429, ex.getStatus());
        permit.release();
    }

    @Test
    void rejectsWhenGlobalConcurrencyIsFull() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.11");
        CfdiAdmissionService service = new CfdiAdmissionService(1, 1, 10,
            Duration.ofMinutes(1), Duration.ofSeconds(60), request);

        CfdiAdmissionService.Permit permit = service.acquire();

        request.setRemoteAddr("203.0.113.12");
        CfdiAdmissionService.CfdiAdmissionRejectedException ex = assertThrows(
            CfdiAdmissionService.CfdiAdmissionRejectedException.class, service::acquire);

        assertEquals(503, ex.getStatus());
        permit.release();
    }

    @Test
    void rejectsAfterRequestsPerWindow() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("203.0.113.13");
        CfdiAdmissionService service = new CfdiAdmissionService(4, 1, 1,
            Duration.ofMinutes(1), Duration.ofSeconds(60), request);

        CfdiAdmissionService.Permit permit = service.acquire();
        permit.release();

        CfdiAdmissionService.CfdiAdmissionRejectedException ex = assertThrows(
            CfdiAdmissionService.CfdiAdmissionRejectedException.class, service::acquire);

        assertEquals(429, ex.getStatus());
    }
}
