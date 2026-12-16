package com.billbuster.integration;

import java.nio.file.Path;
import java.time.LocalDate;

/**
 * CONTRACT FOR MEMBER 3 (OCR & Bill Scanning).
 *
 * Member 3: create a class like {@code TesseractBillExtractor implements BillExtractor},
 * mark it with @Component and @Primary, and the backend will start using it automatically.
 * Any field you cannot read, leave as null. The user will fill it in manually.
 */
public interface BillExtractor {

    ExtractedBill extract(Path billFile) throws Exception;

    record ExtractedBill(
            LocalDate billMonth,
            Double units,
            Double amount,
            Double prevReading,
            Double currReading,
            LocalDate dueDate,
            String consumerNumber) {

        public static ExtractedBill empty() {
            return new ExtractedBill(null, null, null, null, null, null, null);
        }
    }
}
