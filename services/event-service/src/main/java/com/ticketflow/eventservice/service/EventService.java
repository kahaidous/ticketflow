package com.ticketflow.eventservice.service;

import com.ticketflow.eventservice.dto.EventRequest;
import com.ticketflow.eventservice.entities.Event;
import com.ticketflow.eventservice.entities.EventStatus;
import com.ticketflow.eventservice.exceptions.EventNotFoundException;
import com.ticketflow.eventservice.repos.EventRepo;
import com.ticketflow.eventservice.security.Caller;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class EventService {

    private final EventRepo repo;

    public EventService(EventRepo repo) {
        this.repo = repo;
    }

    /** Creates a DRAFT owned by the caller (an ORGANIZER or an ADMIN, checked by the web layer). */
    public Event create(EventRequest request, Caller caller) {
        return repo.save(new Event(request.title(), request.description(), request.venue(),
                request.startsAt(), request.price(), request.capacity(), caller.sub()));
    }

    @Transactional(readOnly = true)
    public Event get(Long id) {
        return repo.findById(id).orElseThrow(() -> new EventNotFoundException(id));
    }

    /** The public catalog: only PUBLISHED events, optionally filtered by venue. */
    @Transactional(readOnly = true)
    public List<Event> listPublished(String venue) {
        if (venue == null || venue.isBlank()) {
            return repo.findByStatusOrderByStartsAtAsc(EventStatus.PUBLISHED);
        }
        return repo.findByStatusAndVenueIgnoreCaseOrderByStartsAtAsc(EventStatus.PUBLISHED, venue.trim());
    }

    /**
     * The events the caller manages, whatever their status (DRAFT, PUBLISHED, CLOSED): an ORGANIZER gets his own,
     * an ADMIN gets all of them. The public catalog cannot be used for this: it only shows PUBLISHED events,
     * so a freshly created draft would never be visible to its author.
     */
    @Transactional(readOnly = true)
    public List<Event> listManaged(Caller caller) {
        if (caller.admin()) {
            return repo.findAll(Sort.by(Sort.Direction.DESC, "startsAt"));
        }
        return repo.findByOrganizerSubOrderByStartsAtDesc(caller.sub());
    }

    public Event update(Long id, EventRequest request, Caller caller) {
        Event event = getManaged(id, caller);
        event.update(request.title(), request.description(), request.venue(),
                request.startsAt(), request.price(), request.capacity());
        return event;
    }

    public Event publish(Long id, Caller caller) {
        Event event = getManaged(id, caller);
        event.publish();
        return event;
    }

    public Event close(Long id, Caller caller) {
        Event event = getManaged(id, caller);
        event.close();
        return event;
    }

    /**
     * Loads an event the caller is allowed to modify: an ADMIN can manage any event, an ORGANIZER only the
     * events he created. Otherwise Spring Security turns the exception into an HTTP 403.
     * (The 404 for an unknown id comes first, so we do not reveal anything beyond what the public catalog shows.)
     */
    private Event getManaged(Long id, Caller caller) {
        Event event = get(id);
        if (!caller.admin() && !event.isOwnedBy(caller.sub())) {
            throw new AccessDeniedException("Only the organizer of this event or an ADMIN can change it");
        }
        return event;
    }
}
