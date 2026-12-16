package com.billbuster.repository;

import com.billbuster.model.UtilityConnection;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConnectionRepository extends JpaRepository<UtilityConnection, Long> {
    List<UtilityConnection> findByUserId(Long userId);

    /** Used to make sure a user only touches their own connections. */
    Optional<UtilityConnection> findByIdAndUserId(Long id, Long userId);
}
