package com.billbuster.integration;

import com.billbuster.model.Bill;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Simple default predictor so the API works from day one:
 * weighted average of the last 3 months (latest month counts most),
 * and the amount is estimated from the recent cost per unit.
 */
@Component
public class MovingAveragePredictor implements UsagePredictor {

    @Override
    public Result predict(List<Bill> history) {
        int n = history.size();
        int window = Math.min(3, n);
        double weightedUnits = 0, weightSum = 0, costPerUnitSum = 0;
        int costCount = 0;

        for (int i = 0; i < window; i++) {
            Bill b = history.get(n - 1 - i);         // newest first
            double weight = window - i;              // 3, 2, 1
            double units = b.getUnits() == null ? 0 : b.getUnits();
            weightedUnits += units * weight;
            weightSum += weight;
            if (b.getAmount() != null && units > 0) {
                costPerUnitSum += b.getAmount() / units;
                costCount++;
            }
        }

        double units = weightedUnits / weightSum;
        double costPerUnit = costCount == 0 ? 0 : costPerUnitSum / costCount;
        return new Result(round(units), round(units * costPerUnit), "weighted-moving-average");
    }

    private static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
