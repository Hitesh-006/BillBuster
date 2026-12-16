package com.billbuster.repository;

import com.billbuster.model.Bill;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BillRepository extends JpaRepository<Bill, Long> {

    /** Oldest first: good for charts and predictions. */
    List<Bill> findByConnectionIdOrderByBillMonthAsc(Long connectionId);

    List<Bill> findByConnectionUserIdOrderByBillMonthDesc(Long userId);

    Optional<Bill> findByIdAndConnectionUserId(Long id, Long userId);

    /** For the daily due-date reminder. */
    List<Bill> findByDueDate(LocalDate dueDate);
}
