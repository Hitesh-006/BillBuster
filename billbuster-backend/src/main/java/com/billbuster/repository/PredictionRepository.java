package com.billbuster.repository;

import com.billbuster.model.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, Long> {
    List<Prediction> findByConnectionIdOrderByMonthDesc(Long connectionId);
}
