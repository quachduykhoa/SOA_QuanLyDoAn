package com.soa.chat.service;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class WsTicketServiceTest {

    @Test
    void ticketIsSingleUseAndRequiresAuthentication() {
        WsTicketService service = new WsTicketService(null, null);

        assertThrows(SecurityException.class, () -> service.issueTicket("SINH_VIEN", "", "No Id"));

        String ticket = service.issueTicket("SINH_VIEN", "SV001", "Nguyễn Minh Quân");
        assertNotNull(ticket);
        assertTrue(ticket.length() >= 32);

        Optional<WsTicketService.TicketSession> first = service.consumeTicket(ticket);
        assertTrue(first.isPresent());
        assertEquals("SV001", first.get().authMaDinhDanh());
        assertEquals("SINH_VIEN", first.get().authRole());
        assertEquals("Nguyễn Minh Quân", first.get().authName());

        assertTrue(service.consumeTicket(ticket).isEmpty());
        assertTrue(service.consumeTicket("invalid-ticket").isEmpty());
    }
}
