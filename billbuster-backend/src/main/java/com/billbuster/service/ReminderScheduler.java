package com.billbuster.service;

import com.billbuster.model.Alert;
import com.billbuster.model.Bill;
import com.billbuster.model.Enums.AlertType;
import com.billbuster.repository.AlertRepository;
import com.billbuster.repository.BillRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Background job (a separate thread): every morning, creates due-date reminders. */
@Service
public class ReminderScheduler {

    private static final Logger log = LoggerFactory.getLogger(ReminderScheduler.class);

    private final BillRepository billRepository;
    private final AlertRepository alertRepository;

    public ReminderScheduler(BillRepository billRepository, AlertRepository alertRepository) {
        this.billRepository = billRepository;
        this.alertRepository = alertRepository;
    }

    /** Runs at 9:00 AM India time every day. */
    @Scheduled(cron = "0 0 9 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void sendDueReminders() {
        LocalDate today = LocalDate.now();
        int count = remind(today.plusDays(3), "is due in 3 days") + remind(today, "is due TODAY");
        log.info("Due-date reminders created: {}", count);
    }

    private int remind(LocalDate dueDate, String text) {
        int n = 0;
        for (Bill b : billRepository.findByDueDate(dueDate)) {
            String what = b.getConnection().getType().name().toLowerCase();
            String amount = b.getAmount() == null ? "" : String.format(" (Rs %.0f)", b.getAmount());
            alertRepository.save(new Alert(b.getConnection().getUser(),
                    "Your " + what + " bill for " + SmartCheckService.MONTH.format(b.getBillMonth()) + amount + " " + text + ".", AlertType.DUE));
            n++;
        }
        return n;
    }
}
