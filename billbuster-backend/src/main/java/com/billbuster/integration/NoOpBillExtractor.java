package com.billbuster.integration;

import org.springframework.stereotype.Component;

import java.nio.file.Path;

/**
 * Placeholder used until Member 3's OCR class is ready.
 * It reads nothing, so every uploaded bill is marked "needs review" and filled in by hand.
 */
@Component
public class NoOpBillExtractor implements BillExtractor {
    @Override
    public ExtractedBill extract(Path billFile) {
        return ExtractedBill.empty();
    }
}
