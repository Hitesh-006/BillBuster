package com.billbuster.service;

import com.billbuster.integration.SpikeDetector;
import com.billbuster.model.Alert;
import com.billbuster.model.Bill;
import com.billbuster.model.Enums.AlertType;
import com.billbuster.model.Enums.UtilityType;
import com.billbuster.model.User;
import com.billbuster.repository.AlertRepository;
import com.billbuster.repository.BillRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Runs after every saved bill: spike detection (Member 4) and the free-units (Gruha Jyothi) check. */
@Service
public class SmartCheckService {

    /** "Nov 2026" in alert messages. */
    public static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    private final BillRepository billRepository;
    private final AlertRepository alertRepository;
    private final SpikeDetector spikeDetector;
    private final double freeUnitsLimit;

    public SmartCheckService(BillRepository billRepository, AlertRepository alertRepository,
                             SpikeDetector spikeDetector,
                             @Value("${billbuster.free-units-limit}") double freeUnitsLimit) {
        this.billRepository = billRepository;
        this.alertRepository = alertRepository;
        this.spikeDetector = spikeDetector;
        this.freeUnitsLimit = freeUnitsLimit;
    }

    public void afterBillSaved(Bill bill) {
        if (bill.getUnits() == null) return;
        User user = bill.getConnection().getUser();

        // 1. Spike check against earlier months only
        List<Bill> previous = billRepository.findByConnectionIdOrderByBillMonthAsc(bill.getConnection().getId())
                .stream()
                .filter(b -> !b.getId().equals(bill.getId()) && b.getBillMonth().isBefore(bill.getBillMonth()))
                .toList();
        spikeDetector.check(previous, bill)
                .ifPresent(msg -> alertRepository.save(new Alert(user, msg, AlertType.SPIKE)));

        // 2. Free units limit (electricity only)
        if (bill.getConnection().getType() == UtilityType.ELECTRICITY && freeUnitsLimit > 0) {
            double used = bill.getUnits();
            if (used > freeUnitsLimit) {
                alertRepository.save(new Alert(user, String.format(
                        "You used %.0f units in %s, above the %.0f free-unit limit. You may be charged for this month.",
                        used, MONTH.format(bill.getBillMonth()), freeUnitsLimit), AlertType.LIMIT));
            } else if (used >= 0.9 * freeUnitsLimit) {
                alertRepository.save(new Alert(user, String.format(
                        "Careful: %.0f of your %.0f free units used in %s.",
                        used, freeUnitsLimit, MONTH.format(bill.getBillMonth())), AlertType.LIMIT));
            }
        }
    }
}
