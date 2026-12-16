package com.billbuster.service;

import com.billbuster.model.Bill;
import com.billbuster.model.Enums.BillSource;
import com.billbuster.model.Enums.UtilityType;
import com.billbuster.model.User;
import com.billbuster.model.UtilityConnection;
import com.billbuster.repository.BillRepository;
import com.billbuster.repository.ConnectionRepository;
import com.billbuster.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/**
 * Fills the logged-in account with 12 months of realistic sample bills
 * so the dashboard, charts and predictions look real in the demo.
 */
@Service
public class DemoDataService {

    // Summer months use more electricity (fans/AC); the last month has a deliberate spike.
    private static final double[] ELECTRICITY_UNITS = {142, 138, 165, 188, 196, 171, 150, 146, 152, 149, 158, 231};
    private static final double[] WATER_KL = {11, 10, 12, 14, 15, 13, 12, 11, 11, 12, 12, 13};

    private final ConnectionRepository connectionRepository;
    private final BillRepository billRepository;
    private final SmartCheckService smartChecks;
    private final CurrentUser currentUser;

    public DemoDataService(ConnectionRepository connectionRepository, BillRepository billRepository,
                           SmartCheckService smartChecks, CurrentUser currentUser) {
        this.connectionRepository = connectionRepository;
        this.billRepository = billRepository;
        this.smartChecks = smartChecks;
        this.currentUser = currentUser;
    }

    @Transactional
    public int seed() {
        User user = currentUser.get();
        UtilityConnection elec = newConnection(user, UtilityType.ELECTRICITY, "BESCOM", "Home");
        UtilityConnection water = newConnection(user, UtilityType.WATER, "BWSSB", "Home");

        LocalDate start = LocalDate.now().withDayOfMonth(1).minusMonths(12);
        Bill lastElec = null;
        for (int i = 0; i < 12; i++) {
            LocalDate month = start.plusMonths(i);
            // Sample rates only, for the demo. Replace with real tariff slabs if you add a calculator.
            lastElec = addBill(elec, month, ELECTRICITY_UNITS[i], ELECTRICITY_UNITS[i] * 7.2);
            addBill(water, month, WATER_KL[i], WATER_KL[i] * 25);
        }
        smartChecks.afterBillSaved(lastElec);   // produces the spike + limit alerts
        return 24;
    }

    private UtilityConnection newConnection(User user, UtilityType type, String provider, String nickname) {
        UtilityConnection c = new UtilityConnection();
        c.setUser(user);
        c.setType(type);
        c.setProvider(provider);
        c.setNickname(nickname);
        return connectionRepository.save(c);
    }

    private Bill addBill(UtilityConnection c, LocalDate month, double units, double amount) {
        Bill b = new Bill();
        b.setConnection(c);
        b.setBillMonth(month);
        b.setUnits(units);
        b.setAmount(Math.round(amount * 100) / 100.0);
        b.setDueDate(month.plusMonths(1).withDayOfMonth(15));
        b.setSource(BillSource.MANUAL);
        return billRepository.save(b);
    }
}
