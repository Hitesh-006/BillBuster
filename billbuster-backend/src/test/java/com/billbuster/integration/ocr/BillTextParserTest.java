package com.billbuster.integration.ocr;

import com.billbuster.integration.BillExtractor.ExtractedBill;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Member 3: checks that bill text is read correctly. Run with: mvn test */
class BillTextParserTest {

    @Test
    void readsAnElectricityBill() {
        String text = """
                BANGALORE ELECTRICITY SUPPLY COMPANY LIMITED
                Account ID: 7845123690      RR No: EH12345
                Bill Date : 05/11/2026
                Billing Period: Nov 2026
                Previous Reading : 4,520
                Present Reading : 4,688
                Units Consumed (kWh) : 168
                Net Amount Payable : Rs. 1,210.50
                Due Date : 20-11-2026
                """;
        ExtractedBill b = BillTextParser.parse(text);
        assertEquals(LocalDate.of(2026, 11, 1), b.billMonth());
        assertEquals(168.0, b.units());
        assertEquals(1210.50, b.amount());
        assertEquals(4520.0, b.prevReading());
        assertEquals(4688.0, b.currReading());
        assertEquals(LocalDate.of(2026, 11, 20), b.dueDate());
        assertEquals("7845123690", b.consumerNumber());
    }

    @Test
    void readsAWaterBillWithMonthNamesAndRupeeSign() {
        String text = """
                BWSSB Water Bill
                Consumer No. : W-55/1203
                Bill Date: 3 Dec 2026
                Consumption (KL): 13
                Total Amount Due ₹ 325.00
                Last date for payment: 18-Dec-2026
                """;
        ExtractedBill b = BillTextParser.parse(text);
        assertEquals(LocalDate.of(2026, 12, 1), b.billMonth());
        assertEquals(13.0, b.units());
        assertEquals(325.0, b.amount());
        assertEquals(LocalDate.of(2026, 12, 18), b.dueDate());
        assertEquals("W-55/1203", b.consumerNumber());
    }

    @Test
    void worksOutUnitsFromMeterReadings() {
        ExtractedBill b = BillTextParser.parse("Old Reading 1200\nNew Reading 1342\nAmount Payable 1022");
        assertEquals(142.0, b.units());
        assertEquals(1022.0, b.amount());
    }

    @Test
    void leavesUnknownFieldsEmpty() {
        ExtractedBill b = BillTextParser.parse("A blurry photo with nothing useful");
        assertNull(b.units());
        assertNull(b.amount());
        assertNull(b.billMonth());
        assertNull(b.dueDate());
        assertEquals(ExtractedBill.empty(), BillTextParser.parse("  "));
    }
}
