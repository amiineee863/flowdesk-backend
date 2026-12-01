package com.flowdesk.backend.service;

import com.flowdesk.backend.entity.Ticket;
import com.flowdesk.backend.entity.TicketEventType;
import com.flowdesk.backend.entity.TicketHistory;
import com.flowdesk.backend.repository.TicketHistoryRepository;
import com.flowdesk.backend.repository.UserRepository;
import com.flowdesk.backend.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketHistoryService {

    private final TicketHistoryRepository historyRepository;
    private final UserRepository userRepository;

    public TicketHistoryService(TicketHistoryRepository historyRepository, UserRepository userRepository) {
        this.historyRepository = historyRepository;
        this.userRepository = userRepository;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void record(Ticket ticket, AuthUser actor, TicketEventType type, Object oldValue, Object newValue) {
        TicketHistory entry = new TicketHistory();
        entry.setTicket(ticket);
        entry.setActor(userRepository.getReferenceById(actor.id()));
        entry.setEventType(type);
        entry.setOldValue(truncate(oldValue));
        entry.setNewValue(truncate(newValue));
        historyRepository.save(entry);
    }

    public void record(Ticket ticket, AuthUser actor, TicketEventType type) {
        record(ticket, actor, type, null, null);
    }

    private static String truncate(Object value) {
        if (value == null) {
            return null;
        }
        String s = value.toString();
        return s.length() > 255 ? s.substring(0, 252) + "..." : s;
    }
}
