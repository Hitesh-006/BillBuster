package com.billbuster.integration;

import com.billbuster.model.Bill;

import java.util.List;
import java.util.Optional;

/**
 * CONTRACT FOR MEMBER 4: abnormal usage detection.
 * Return a message if {@code latest} looks abnormal compared with {@code previous}
 * (oldest -> newest, may be empty), otherwise Optional.empty().
 */
public interface SpikeDetector {
    Optional<String> check(List<Bill> previous, Bill latest);
}
