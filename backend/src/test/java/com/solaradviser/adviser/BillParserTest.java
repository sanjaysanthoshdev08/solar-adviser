package com.solaradviser.adviser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

/**
 * The bill text below is made up in the usual bill layout (no real customer data).
 * When real KSEB bills are available, add their text here (with personal details removed) as more tests.
 */
class BillParserTest {

    @Test
    void readsATypicalBill() {
        String text = """
                KERALA STATE ELECTRICITY BOARD
                Consumer No : 1234567890123   Tariff : LT-1A   Phase : Single
                Connected Load : 3.5 kW
                Bill Period : 10/01/2026 to 11/03/2026
                No. of Days : 60
                Previous Reading 10/01/2026  10450
                Present Reading 11/03/2026  10862
                Units Consumed : 412
                Energy Charges        2,180.50
                Fixed Charges           140.00
                Net Payable : Rs. 2,566.00
                """;
        BillFields f = BillParser.parse(text).fields();
        assertEquals(412, f.units());
        assertEquals(60, f.days());
        assertEquals(2566.00, f.amount());
        assertEquals(LocalDate.of(2026, 1, 10), f.periodFrom());
        assertEquals(LocalDate.of(2026, 3, 11), f.periodTo());
        assertEquals(3.5, f.connectedLoadKw());
        assertEquals(1, f.phase());
        assertEquals("LT-1A", f.tariff());
    }

    @Test
    void usesMeterReadingsWhenUnitsAreNotWritten() {
        String text = """
                Previous Reading : 5000
                Present Reading : 5320
                Amount Payable 1800
                From 01-Feb-26 to 02-Apr-26
                Connected Load 2500 W   3 Phase
                """;
        BillFields f = BillParser.parse(text).fields();
        assertEquals(320, f.units());
        assertEquals(1800.0, f.amount());
        assertEquals(60, f.days()); // from the dates
        assertEquals(2.5, f.connectedLoadKw());
        assertEquals(3, f.phase());
    }

    @Test
    void leavesUnknownValuesEmptyInsteadOfGuessing() {
        BillFields f = BillParser.parse("Thank you for paying. Rs 500 discount on 200 units next time.").fields();
        assertNull(f.units());
        assertNull(f.amount());
        assertNull(f.days());
    }
}
