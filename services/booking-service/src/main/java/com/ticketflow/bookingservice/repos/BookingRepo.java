package com.ticketflow.bookingservice.repos;

import com.ticketflow.bookingservice.entities.Booking;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingRepo extends JpaRepository<Booking, Long> {

    List<Booking> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId);

    /** The bookings of ONE user (identified by the Keycloak sub): what a CUSTOMER is allowed to list. */
    List<Booking> findByCustomerSubOrderByCreatedAtDescIdDesc(String customerSub);

    List<Booking> findAllByOrderByCreatedAtDescIdDesc();
}
