package com.ticketflow.notificationservice.repos;

import com.ticketflow.notificationservice.entities.Notification;
import java.time.Instant;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepo extends JpaRepository<Notification, Long> {

    /** Was this event already turned into a notification? (cheap check before the insert) */
    boolean existsByEventId(String eventId);

    /** The notifications of a customer, newest first. */
    Page<Notification> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId, Pageable pageable);

    /** Same, only those not read yet. */
    Page<Notification> findByCustomerIdAndReadAtIsNullOrderByCreatedAtDescIdDesc(Long customerId, Pageable pageable);

    /** The number shown on the bell icon. */
    long countByCustomerIdAndReadAtIsNull(Long customerId);

    /** "Mark all as read" in one statement. Returns how many notifications changed. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update Notification n set n.readAt = :now where n.customerId = :customerId and n.readAt is null")
    int markAllRead(@Param("customerId") Long customerId, @Param("now") Instant now);
}
