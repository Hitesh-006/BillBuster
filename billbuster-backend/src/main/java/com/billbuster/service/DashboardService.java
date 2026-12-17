package com.billbuster.service;

import com.billbuster.dto.Dtos.*;
import com.billbuster.integration.UsagePredictor;
import com.billbuster.model.Bill;
import com.billbuster.model.Enums.UtilityType;
import com.billbuster.model.User;
import com.billbuster.model.UtilityConnection;
import com.billbuster.repository.AlertRepository;
import com.billbuster.repository.BillRepository;
import com.billbuster.repository.ConnectionRepository;
import com.billbuster.security.CurrentUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Everything the home screen needs, in one call. Every percentage and SPIKE/NORMAL status the website
 * shows is worked out here, from the same bills and the same spike rule, so the numbers always agree.
 */
@Service
public class DashboardService {

    private final ConnectionRepository connectionRepository;
    private final BillRepository billRepository;
    private final AlertRepository alertRepository;
    private final CurrentUser currentUser;
    private final UsagePredictor predictor;
    private final double freeUnitsLimit;
    private final double spikeFactor;

    public DashboardService(ConnectionRepository connectionRepository, BillRepository billRepository,
                            AlertRepository alertRepository, CurrentUser currentUser, UsagePredictor predictor,
                            @Value("${billbuster.free-units-limit}") double freeUnitsLimit,
                            @Value("${billbuster.spike-factor}") double spikeFactor) {
        this.connectionRepository = connectionRepository;
        this.billRepository = billRepository;
        this.alertRepository = alertRepository;
        this.currentUser = currentUser;
        this.predictor = predictor;
        this.freeUnitsLimit = freeUnitsLimit;
        this.spikeFactor = spikeFactor;
    }

    @Transactional(readOnly = true)
    public DashboardResponse get() {
        User user = currentUser.get();
        List<ConnectionSummary> summaries = new ArrayList<>();
        for (UtilityConnection c : connectionRepository.findByUserId(user.getId())) {
            summaries.add(summarise(c));
        }
        return new DashboardResponse(user.getName(), alertRepository.countByUserIdAndReadFalse(user.getId()),
                spikeFactor, summaries);
    }

    private ConnectionSummary summarise(UtilityConnection c) {
        List<Bill> bills = billRepository.findByConnectionIdOrderByBillMonthAsc(c.getId());
        int year = LocalDate.now().getYear();

        double spentThisYear = bills.stream()
                .filter(b -> b.getBillMonth().getYear() == year && b.getAmount() != null)
                .mapToDouble(Bill::getAmount).sum();
        double avgUnits = bills.stream()
                .filter(b -> b.getUnits() != null)
                .mapToDouble(Bill::getUnits).average().orElse(0);

        // Every bill compared with the 3 before it (same rule as the spike alerts)
        List<MonthPoint> all = new ArrayList<>();
        for (int i = 0; i < bills.size(); i++) {
            Bill b = bills.get(i);
            Double average = averageUnitsBefore(bills, i);
            Double change = percent(b.getUnits(), average);
            boolean spike = average != null && b.getUnits() != null && b.getUnits() >= average * spikeFactor;
            all.add(new MonthPoint(b.getId(), b.getBillMonth(), b.getUnits(), b.getAmount(), change, spike));
        }
        // Last 12 months for the charts
        List<MonthPoint> history = all.subList(Math.max(0, all.size() - 12), all.size());

        Bill latest = bills.isEmpty() ? null : bills.get(bills.size() - 1);
        MonthPoint latestPoint = all.isEmpty() ? null : all.get(all.size() - 1);
        String status = latestPoint == null ? "NO_DATA" : latestPoint.spike() ? "SPIKE" : "NORMAL";

        PredictionResponse prediction = null;
        Double predictionChange = null;
        List<Bill> withUnits = bills.stream().filter(b -> b.getUnits() != null).toList();
        if (!withUnits.isEmpty()) {
            UsagePredictor.Result r = predictor.predict(withUnits);
            LocalDate next = withUnits.get(withUnits.size() - 1).getBillMonth().plusMonths(1);
            prediction = new PredictionResponse(c.getId(), next, r.predictedUnits(), r.predictedAmount(), r.method());
            predictionChange = percent(r.predictedAmount(), latest == null ? null : latest.getAmount());
        }

        Double limit = null, usedPercent = null;
        if (c.getType() == UtilityType.ELECTRICITY && freeUnitsLimit > 0) {
            limit = freeUnitsLimit;
            if (latest != null && latest.getUnits() != null) {
                usedPercent = Math.round(latest.getUnits() / freeUnitsLimit * 1000) / 10.0;
            }
        }

        return new ConnectionSummary(
                ConnectionResponse.from(c),
                latest == null ? null : BillResponse.from(latest),
                Math.round(spentThisYear * 100) / 100.0,
                Math.round(avgUnits * 10) / 10.0,
                history, limit, usedPercent,
                latestPoint == null ? null : round1(averageUnitsBefore(bills, bills.size() - 1)),
                latestPoint == null ? null : latestPoint.changePercent(),
                status, prediction, predictionChange);
    }

    /** Average units of up to 3 bills before index i, or null if there are none. */
    private static Double averageUnitsBefore(List<Bill> bills, int i) {
        double sum = 0;
        int count = 0;
        for (int j = i - 1; j >= 0 && count < 3; j--) {
            if (bills.get(j).getUnits() != null) {
                sum += bills.get(j).getUnits();
                count++;
            }
        }
        return count == 0 ? null : sum / count;
    }

    /** (value - base) / base in percent, one decimal; null if either is missing or base is 0. */
    private static Double percent(Double value, Double base) {
        if (value == null || base == null || base == 0) return null;
        return round1((value - base) / base * 100);
    }

    private static Double round1(Double v) {
        return v == null ? null : Math.round(v * 10) / 10.0;
    }
}
