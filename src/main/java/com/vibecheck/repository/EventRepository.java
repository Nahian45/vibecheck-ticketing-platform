package com.vibecheck.repository;

import com.vibecheck.entity.Event;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Integer> {
    // This single line handles your category sorting/filtering!
    List<Event> findByCategory(String category);
    // Finds all events created by a specific organizer
    boolean existsByTitle(String title);
    List<Event> findByOrganizerId(Integer organizerId);
    // Row lock: concurrent buyers wait here, so stock cannot be oversold
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Event e where e.eventId = :id")
    Optional<Event> findForUpdate(Integer id);
}