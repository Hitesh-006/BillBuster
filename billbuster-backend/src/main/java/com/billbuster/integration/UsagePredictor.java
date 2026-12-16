package com.billbuster.integration;

import com.billbuster.model.Bill;

import java.util.List;

/**
 * CONTRACT FOR MEMBER 4 (AI & Smart Analytics): next-month prediction.
 *
 * Member 4: write a better class that implements this, mark it @Component and @Primary.
 * {@code history} is ordered oldest -> newest and is never empty.
 */
public interface UsagePredictor {

    Result predict(List<Bill> history);

    record Result(double predictedUnits, double predictedAmount, String method) {}
}
