package com.billbuster.integration;

import com.billbuster.model.Bill;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Default: flags a bill whose units are more than spike-factor x the average of the last 3 bills. */
@Component
public class AverageSpikeDetector implements SpikeDetector {

    private final double factor;

    public AverageSpikeDetector(@Value("${billbuster.spike-factor}") double factor) {
        this.factor = factor;
    }

    @Override
    public Optional<String> check(List<Bill> previous, Bill latest) {
        if (previous.isEmpty() || latest.getUnits() == null) return Optional.empty();

        List<Bill> recent = previous.subList(Math.max(0, previous.size() - 3), previous.size());
        double avg = recent.stream()
                .filter(b -> b.getUnits() != null)
                .mapToDouble(Bill::getUnits)
                .average().orElse(0);
        if (avg <= 0) return Optional.empty();

        double ratio = latest.getUnits() / avg;
        if (ratio >= factor) {
            int percent = (int) Math.round((ratio - 1) * 100);
            String what = latest.getConnection().getType().name().toLowerCase();
            return Optional.of(String.format(
                    "Your %s usage for %s is %d%% higher than your recent average (%.0f vs %.0f units). "
                    + "Check for a faulty appliance or leak.",
                    what, DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH).format(latest.getBillMonth()), percent, latest.getUnits(), avg));
        }
        return Optional.empty();
    }
}
