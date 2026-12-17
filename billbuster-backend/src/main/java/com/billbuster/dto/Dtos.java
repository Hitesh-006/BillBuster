package com.billbuster.dto;

import com.billbuster.model.*;
import com.billbuster.model.Enums.*;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * All request/response shapes (JSON) in one place.
 * Share this file with Member 1 (frontend) so they know exactly what to send and receive.
 */
public final class Dtos {
    private Dtos() {}

    // ---------- Auth ----------
    public record RegisterRequest(
            @NotBlank String name,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 6, message = "must be at least 6 characters") String password,
            String city) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {}

    public record AuthResponse(String token, Long userId, String name, String email) {}

    // ---------- Connections ----------
    public record ConnectionRequest(
            @NotNull UtilityType type,
            String consumerNumber,
            String provider,
            String nickname) {}

    public record ConnectionResponse(Long id, UtilityType type, String consumerNumber, String provider, String nickname) {
        public static ConnectionResponse from(UtilityConnection c) {
            return new ConnectionResponse(c.getId(), c.getType(), c.getConsumerNumber(), c.getProvider(), c.getNickname());
        }
    }

    // ---------- Bills ----------
    public record BillRequest(
            @NotNull Long connectionId,
            @NotNull LocalDate billMonth,
            @NotNull @PositiveOrZero Double units,
            @NotNull @PositiveOrZero Double amount,
            @PositiveOrZero Double prevReading,
            @PositiveOrZero Double currReading,
            LocalDate dueDate) {}

    public record BillResponse(
            Long id, Long connectionId, UtilityType type, LocalDate billMonth,
            Double units, Double amount, Double prevReading, Double currReading,
            LocalDate dueDate, BillSource source, boolean hasFile) {
        public static BillResponse from(Bill b) {
            return new BillResponse(
                    b.getId(), b.getConnection().getId(), b.getConnection().getType(), b.getBillMonth(),
                    b.getUnits(), b.getAmount(), b.getPrevReading(), b.getCurrReading(),
                    b.getDueDate(), b.getSource(), b.getFilePath() != null);
        }
    }

    /** Returned after an upload: the saved bill plus what OCR could and couldn't read. */
    public record UploadResponse(BillResponse bill, boolean needsReview, List<String> missingFields) {}

    // ---------- Alerts ----------
    public record AlertResponse(Long id, String message, AlertType type, boolean read, LocalDateTime createdAt) {
        public static AlertResponse from(Alert a) {
            return new AlertResponse(a.getId(), a.getMessage(), a.getType(), a.isRead(), a.getCreatedAt());
        }
    }

    // ---------- Predictions ----------
    public record PredictionResponse(Long connectionId, LocalDate month, Double predictedUnits,
                                     Double predictedAmount, String method) {}

    // ---------- Dashboard ----------
    /**
     * One bill on the chart. changePercent compares its units with the average of the 3 bills before it;
     * spike is true when that is at or above the spike factor. Null/false when there is no earlier bill.
     */
    public record MonthPoint(Long billId, LocalDate month, Double units, Double amount,
                             Double changePercent, boolean spike) {}

    public record ConnectionSummary(
            ConnectionResponse connection,
            BillResponse latestBill,
            double totalSpentThisYear,
            double averageUnits,
            List<MonthPoint> history,
            /** Only for electricity: free units used vs limit (Gruha Jyothi). */
            Double freeUnitsLimit,
            Double freeUnitsUsedPercent,
            /** Average units of the 3 bills before the latest one (null if there are none). */
            Double recentAverageUnits,
            /** Latest units compared with recentAverageUnits, in percent (+29.3 means 29.3% higher). */
            Double changePercent,
            /** NORMAL, SPIKE, or NO_DATA when there are no bills yet. */
            String status,
            /** Next month's prediction (null without bills). Not saved; GET /api/predictions/{id} saves one. */
            PredictionResponse prediction,
            /** Predicted amount compared with the latest bill's amount, in percent. */
            Double predictionChangePercent) {}

    /** spikeFactor is the rule used for every SPIKE above (1.3 = 30% over the recent average). */
    public record DashboardResponse(String userName, long unreadAlerts, double spikeFactor,
                                    List<ConnectionSummary> connections) {}

    // ---------- Errors ----------
    public record ErrorResponse(int status, String error, String message, LocalDateTime time) {}
}
