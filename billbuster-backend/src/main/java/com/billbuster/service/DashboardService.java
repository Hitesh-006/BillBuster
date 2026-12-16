package com.billbuster.service;

import com.billbuster.dto.Dtos.*;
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

/** Everything the home screen needs, in one call. */
@Service
public class DashboardService {

    private final ConnectionRepository connectionRepository;
    private final BillRepository billRepository;
    private final AlertRepository alertRepository;
    private final CurrentUser currentUser;
    private final double freeUnitsLimit;

    public DashboardService(ConnectionRepository connectionRepository, BillRepository billRepository,
                            AlertRepository alertRepository, CurrentUser currentUser,
                            @Value("${billbuster.free-units-limit}") double freeUnitsLimit) {
        this.connectionRepository = connectionRepository;
        this.billRepository = billRepository;
        this.alertRepository = alertRepository;
        this.currentUser = currentUser;
        this.freeUnitsLimit = freeUnitsLimit;
    }

    @Transactional(readOnly = true)
    public DashboardResponse get() {
        User user = currentUser.get();
        List<ConnectionSummary> summaries = new ArrayList<>();
        for (UtilityConnection c : connectionRepository.findByUserId(user.getId())) {
            summaries.add(summarise(c));
        }
        return new DashboardResponse(user.getName(), alertRepository.countByUserIdAndReadFalse(user.getId()), summaries);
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

        // Last 12 months for the charts
        List<MonthPoint> history = bills.subList(Math.max(0, bills.size() - 12), bills.size()).stream()
                .map(b -> new MonthPoint(b.getBillMonth(), b.getUnits(), b.getAmount()))
                .toList();

        Bill latest = bills.isEmpty() ? null : bills.get(bills.size() - 1);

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
                history, limit, usedPercent);
    }
}
