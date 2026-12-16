package com.billbuster.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "predictions")
public class Prediction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id")
    private UtilityConnection connection;

    /** The month being predicted (1st day of month). */
    @Column(name = "prediction_month")
    private LocalDate month;

    private Double predictedUnits;
    private Double predictedAmount;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Prediction() {}

    public Prediction(UtilityConnection connection, LocalDate month, Double predictedUnits, Double predictedAmount) {
        this.connection = connection;
        this.month = month;
        this.predictedUnits = predictedUnits;
        this.predictedAmount = predictedAmount;
    }

    public Long getId() { return id; }
    public UtilityConnection getConnection() { return connection; }
    public LocalDate getMonth() { return month; }
    public Double getPredictedUnits() { return predictedUnits; }
    public Double getPredictedAmount() { return predictedAmount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
