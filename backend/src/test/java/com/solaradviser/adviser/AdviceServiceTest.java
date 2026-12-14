package com.solaradviser.adviser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.solaradviser.adviser.AdviceRequest.ApplianceCount;
import com.solaradviser.adviser.AdviceRequest.Bill;

class AdviceServiceTest {

    /** Fixed sunlight so the numbers are predictable (no call to NASA). */
    private final SolarDataService sun = new SolarDataService() {
        @Override
        public boolean isDistrict(String name) {
            return true;
        }

        @Override
        public SunData sunFor(String district) {
            return new SunData(district, 5.0, 4.0, "test");
        }
    };

    private final AdviceService service = new AdviceService(sun);

    // 3 bills of 60 days, 360 units each = 6 units a day = 180 a month, Rs 7 per unit
    private static final List<Bill> BILLS = List.of(
            new Bill(360, 60, 2520.0), new Bill(360, 60, 2520.0), new Bill(360, 60, 2520.0));

    // 4 LED bulbs (36 W) + 2 fans (150 W) + TV (100 W) + Wi-Fi (15 W) = 301 W
    private static final List<ApplianceCount> BASIC = List.of(
            new ApplianceCount("led-bulb", 4), new ApplianceCount("fan", 2),
            new ApplianceCount("tv", 1), new ApplianceCount("wifi", 1));

    private AdviceRequest request(double cutHours, boolean roof, String goal, List<ApplianceCount> appliances) {
        return new AdviceRequest(BILLS, 5.0, 1, "Ernakulam", cutHours, false, roof, null, goal, appliances);
    }

    @Test
    void usageFromBills() {
        AdviceResponse r = service.advise(request(0, true, "save", BASIC));
        assertEquals(6.0, r.usage().dailyUnits());
        assertEquals(180, r.usage().monthlyUnits());
        assertEquals(7.0, r.usage().costPerUnit());
        assertEquals(1260, r.usage().monthlyBill());
    }

    @Test
    void noPowerCutsAndRoofGivesOnGrid() {
        AdviceResponse r = service.advise(request(0, true, "save", BASIC));
        assertEquals("ON_GRID", r.main().type());
        // 6 units / (5 sun hours x 0.75) = 1.6 kW -> rounded up to 2 kW
        assertEquals(2.0, r.main().solar().kw());
        assertEquals(4, r.main().solar().panels());         // 2000 / 550 = 3.6 -> 4
        assertEquals(225, r.main().solar().monthlyUnits()); // 2 x 5 x 0.75 x 30
        assertEquals(100, r.main().solar().coveragePercent());
        assertEquals(1260, r.main().solar().monthlySavings()); // capped at what you use: 180 x 7
        assertEquals(60000, r.main().subsidy().amount());   // 2 kW x 30,000
        assertNull(r.main().backup());
    }

    @Test
    void powerCutsAndBothGivesHybrid() {
        AdviceResponse r = service.advise(request(3, true, "both", BASIC));
        assertEquals("HYBRID", r.main().type());
        assertNotNull(r.main().solar());
        assertNotNull(r.main().backup());
        assertEquals(903, r.main().backup().backupWh()); // 301 W x 3 h
        assertTrue(r.alternatives().stream().anyMatch(a -> a.type().equals("ON_GRID")));
    }

    @Test
    void noRoofWithPowerCutsGivesInverter() {
        AdviceResponse r = service.advise(request(2, false, "both", BASIC));
        assertEquals("INVERTER_UPS", r.main().type());
        AdviceResponse.Backup b = r.main().backup();
        assertEquals(301, b.loadWatts());
        // 301 W x 1.25 / 0.8 = 470 VA -> 600 VA, 12 V
        assertEquals(600, b.inverterVa());
        assertEquals(12, b.systemVolts());
        // 602 Wh / 0.85 / 0.5 = 1416 Wh -> one 150 Ah battery
        assertEquals(1, b.leadAcidBatteries());
        assertNull(r.main().solar());
    }

    @Test
    void motorStartingPowerSizesTheInverter() {
        List<ApplianceCount> withPump = List.of(new ApplianceCount("fan", 2), new ApplianceCount("pump-one", 1));
        AdviceResponse r = service.advise(request(2, false, "backup", withPump));
        // 900 W running; 1 HP pump starts at ~3x: 900 + 1500 = 2400 W / 0.8 = 3000 VA
        assertEquals(2400, r.main().backup().startWatts());
        assertEquals(3000, r.main().backup().inverterVa());
        assertEquals(48, r.main().backup().systemVolts());
        assertEquals(0, r.main().backup().leadAcidBatteries() % 4); // 48 V = 4 batteries in series
    }

    @Test
    void noGridGivesOffGridSizedForMonsoon() {
        AdviceRequest req = new AdviceRequest(BILLS, null, null, "Wayanad", 24.0, true, true, null, "both", BASIC);
        AdviceResponse r = service.advise(req);
        assertEquals("OFF_GRID", r.main().type());
        // 6 / (4 worst-month hours x 0.65) = 2.3 -> 2.5 kW
        assertEquals(2.5, r.main().solar().kw());
    }

    @Test
    void smallRoofLimitsTheSize() {
        AdviceRequest req = new AdviceRequest(List.of(new Bill(1200, 60, null)), null, null, "Kollam", 0.0, false,
                true, 250, "save", null);
        AdviceResponse r = service.advise(req);
        // needs 20 units/day -> 5.5 kW, but 250 sq ft fits 2.5 kW
        assertEquals(2.5, r.main().solar().kw());
        assertNull(r.main().solar().monthlySavings()); // no amount given
        assertTrue(r.notes().stream().anyMatch(n -> n.contains("250 sq ft")));
    }
}
