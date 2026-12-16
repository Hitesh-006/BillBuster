package com.billbuster.model;

import com.billbuster.model.Enums.BillSource;
import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bills")
public class Bill {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id")
    private UtilityConnection connection;

    /** Always stored as the 1st day of the bill month, e.g. 2026-11-01. */
    private LocalDate billMonth;

    /** kWh for electricity, kilolitres for water. */
    private Double units;

    /** Amount in rupees. */
    private Double amount;

    private Double prevReading;
    private Double currReading;
    private LocalDate dueDate;

    /** Path of the uploaded photo/PDF, if any. */
    private String filePath;

    @Enumerated(EnumType.STRING)
    private BillSource source = BillSource.MANUAL;

    private LocalDateTime createdAt = LocalDateTime.now();

    public Bill() {}

    public Long getId() { return id; }
    public UtilityConnection getConnection() { return connection; }
    public void setConnection(UtilityConnection connection) { this.connection = connection; }
    public LocalDate getBillMonth() { return billMonth; }
    public void setBillMonth(LocalDate billMonth) { this.billMonth = billMonth; }
    public Double getUnits() { return units; }
    public void setUnits(Double units) { this.units = units; }
    public Double getAmount() { return amount; }
    public void setAmount(Double amount) { this.amount = amount; }
    public Double getPrevReading() { return prevReading; }
    public void setPrevReading(Double prevReading) { this.prevReading = prevReading; }
    public Double getCurrReading() { return currReading; }
    public void setCurrReading(Double currReading) { this.currReading = currReading; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
    public BillSource getSource() { return source; }
    public void setSource(BillSource source) { this.source = source; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
