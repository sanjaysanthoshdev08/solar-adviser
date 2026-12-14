package com.solaradviser.adviser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.solaradviser.adviser.AdviceResponse.Backup;
import com.solaradviser.adviser.AdviceResponse.Recommendation;
import com.solaradviser.adviser.AdviceResponse.Solar;
import com.solaradviser.adviser.AdviceResponse.Subsidy;
import com.solaradviser.adviser.AdviceResponse.Usage;
import com.solaradviser.common.ApiException;

/**
 * Turns confirmed bill numbers and the customer's answers into advice.
 * Plain, explainable rules: every number shown to the customer comes from the formulas below,
 * and every assumption is listed in the response notes. Change the constants here to tune the advice.
 */
@Service
public class AdviceService {

    // --- Solar ---
    static final double PERFORMANCE_RATIO = 0.75;      // losses: heat, dust, wiring, inverter
    static final double OFF_GRID_RATIO = 0.65;         // off-grid also loses energy in the batteries
    static final int PANEL_WATTS = 550;
    static final int SQFT_PER_KW = 100;                // shadow-free roof area per kW
    static final double MIN_SOLAR_KW = 1.0;

    // --- Backup ---
    static final double POWER_FACTOR = 0.8;            // VA = W / 0.8
    static final double LOAD_MARGIN = 1.25;            // 25% spare so the inverter is not run at full load
    static final double INVERTER_EFFICIENCY = 0.85;
    static final double LEAD_ACID_USABLE = 0.5;        // tubular lead-acid lasts longer if used only to 50%
    static final double LITHIUM_USABLE = 0.8;
    static final int BATTERY_AH = 150;
    static final double OFF_GRID_NIGHT_SHARE = 0.6;    // share of daily use after sunset, from batteries
    static final int[] INVERTER_SIZES_VA = {600, 900, 1100, 1500, 2000, 2500, 3000, 3500, 5000, 7500, 10000};

    // --- Bills ---
    static final int DEFAULT_BILL_DAYS = 60;           // KSEB home bills usually cover 2 months

    // --- PM Surya Ghar: Muft Bijli Yojana (on-grid rooftop solar for homes). Check current rules. ---
    static final int SUBSIDY_PER_KW_FIRST_2 = 30000;
    static final int SUBSIDY_THIRD_KW = 18000;
    static final int SUBSIDY_MAX = 78000;

    private final SolarDataService solarData;

    public AdviceService(SolarDataService solarData) {
        this.solarData = solarData;
    }

    public AdviceResponse advise(AdviceRequest req) {
        if (!solarData.isDistrict(req.district())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "BAD_DISTRICT", "Please choose your district from the list.");
        }
        List<String> notes = new ArrayList<>();
        Usage usage = usage(req, notes);
        Load load = load(req);

        double cut = req.powerCutHours();
        boolean roofOk = req.hasRoof() && (req.roofAreaSqft() == null || req.roofAreaSqft() == 0
                || req.roofAreaSqft() >= SQFT_PER_KW * MIN_SOLAR_KW);
        if (req.hasRoof() && !roofOk) {
            notes.add("Your roof area is less than " + SQFT_PER_KW + " sq ft, which is too small for even 1 kW of panels.");
        }

        Recommendation onGrid = roofOk ? onGrid(req, usage, notes) : null;
        Recommendation hybrid = roofOk && load != null && cut > 0 ? hybrid(req, usage, load, notes) : null;
        Recommendation ups = load != null && cut > 0 ? inverterUps(load, cut) : null;

        Recommendation main;
        List<Recommendation> alternatives = new ArrayList<>();
        if (Boolean.TRUE.equals(req.noGrid())) {
            main = offGrid(req, usage, load, roofOk, notes);
        } else if (!roofOk) {
            main = ups != null ? ups : none(cut, load, roofOk);
        } else if (req.goal().equals("backup")) {
            main = ups != null ? ups : none(cut, load, roofOk);
            addIfPresent(alternatives, hybrid, onGrid);
        } else if (req.goal().equals("both") ? cut > 0 : cut >= 2) {
            main = hybrid != null ? hybrid : onGrid;
            addIfPresent(alternatives, onGrid, ups);
        } else {
            main = onGrid;
            addIfPresent(alternatives, hybrid, ups);
        }
        alternatives.remove(main);

        if (load == null && cut > 0) {
            notes.add("Choose the appliances you need during power cuts to get the battery and inverter size.");
        }
        notes.add("Sunlight for " + usage.district() + ": " + usage.sunHours() + " hours of full sun per day on average ("
                + usage.sunSource() + "). The lowest month (monsoon) is " + usage.sunHoursWorstMonth() + " hours.");
        notes.add("Solar sizes assume " + PANEL_WATTS + " W panels, " + Math.round(PERFORMANCE_RATIO * 100)
                + "% of the panels' rating reaching your home, and about " + SQFT_PER_KW
                + " sq ft of shadow-free roof per kW.");
        notes.add("Battery sizes assume " + BATTERY_AH + " Ah 12 V tubular batteries used to "
                + Math.round(LEAD_ACID_USABLE * 100) + "%, or lithium used to " + Math.round(LITHIUM_USABLE * 100)
                + "%, and an inverter efficiency of " + Math.round(INVERTER_EFFICIENCY * 100) + "%.");
        notes.add("This is an estimate from your bills and answers. A site visit confirms roof shade, wiring and the final size.");

        return new AdviceResponse(usage, main, alternatives, notes);
    }

    // ---------------------------------------------------------------- usage

    private Usage usage(AdviceRequest req, List<String> notes) {
        int totalUnits = 0;
        int totalDays = 0;
        double highestMonthly = 0;
        double amountSum = 0;
        int unitsWithAmount = 0;
        boolean usedDefaultDays = false;
        for (AdviceRequest.Bill bill : req.bills()) {
            int days = bill.days() == null ? DEFAULT_BILL_DAYS : bill.days();
            usedDefaultDays |= bill.days() == null;
            totalUnits += bill.units();
            totalDays += days;
            highestMonthly = Math.max(highestMonthly, bill.units() * 30.0 / days);
            if (bill.amount() != null && bill.amount() > 0) {
                amountSum += bill.amount();
                unitsWithAmount += bill.units();
            }
        }
        if (usedDefaultDays) {
            notes.add("Where the bill days were not given, we used " + DEFAULT_BILL_DAYS
                    + " days (KSEB home bills usually cover 2 months).");
        }
        double daily = (double) totalUnits / totalDays;
        int monthly = (int) Math.round(daily * 30);
        Double costPerUnit = unitsWithAmount > 0 ? round2(amountSum / unitsWithAmount) : null;
        Integer monthlyBill = costPerUnit != null ? (int) Math.round(costPerUnit * daily * 30) : null;

        SolarDataService.SunData sun = solarData.sunFor(req.district());
        return new Usage(round2(daily), monthly, (int) Math.round(highestMonthly), costPerUnit, monthlyBill,
                sun.district(), sun.annual(), sun.worstMonth(), sun.source());
    }

    // ---------------------------------------------------------------- load

    /** Appliances the customer wants running during power cuts. */
    record Load(int watts, int startWatts, double dutyWatts) {}

    private Load load(AdviceRequest req) {
        if (req.appliances() == null) {
            return null;
        }
        int watts = 0;
        double dutyWatts = 0;
        int biggestMotorExtra = 0;
        for (AdviceRequest.ApplianceCount ac : req.appliances()) {
            if (ac.count() == 0) {
                continue;
            }
            Appliances.Appliance a = Appliances.byKey(ac.key()).orElseThrow(() -> new ApiException(
                    HttpStatus.BAD_REQUEST, "BAD_APPLIANCE", "Unknown appliance: " + ac.key()));
            watts += a.watts() * ac.count();
            dutyWatts += a.watts() * ac.count() * a.duty();
            if (a.motor()) {
                biggestMotorExtra = Math.max(biggestMotorExtra, a.watts() * 2); // starts at ~3x: 2x extra
            }
        }
        return watts == 0 ? null : new Load(watts, watts + biggestMotorExtra, dutyWatts);
    }

    // ---------------------------------------------------------------- recommendations

    private Recommendation onGrid(AdviceRequest req, Usage usage, List<String> notes) {
        Solar solar = solar(req, usage, usage.sunHours(), PERFORMANCE_RATIO, notes);
        List<String> reasons = new ArrayList<>();
        reasons.add("Panels make about " + solar.monthlyUnits() + " units a month, about " + solar.coveragePercent()
                + "% of the " + usage.monthlyUnits() + " units you use.");
        reasons.add("No batteries: the lowest cost per unit and almost no upkeep.");
        reasons.add("Extra power in the day goes to the KSEB grid (net metering) and is set against your bill.");
        reasons.add("It switches off during power cuts (a safety rule for workers on the line), so it gives no backup.");
        return new Recommendation("ON_GRID", "On-grid solar " + kw(solar.kw()),
                "Cut your electricity bill with rooftop solar connected to the KSEB grid.",
                reasons, solar, null, subsidy(solar.kw()));
    }

    private Recommendation hybrid(AdviceRequest req, Usage usage, Load load, List<String> notes) {
        Solar solar = solar(req, usage, usage.sunHours(), PERFORMANCE_RATIO, notes);
        Backup backup = backup(load, req.powerCutHours(), load.dutyWatts() * req.powerCutHours(),
                (int) Math.round(solar.kw() * 1000));
        List<String> reasons = new ArrayList<>();
        reasons.add("Panels make about " + solar.monthlyUnits() + " units a month, about " + solar.coveragePercent()
                + "% of your use, so your bill comes down.");
        reasons.add("Batteries keep your chosen appliances (" + load.watts() + " W) running for "
                + hours(req.powerCutHours()) + " of power cuts.");
        reasons.add("Solar charges the batteries in the day, so they are full when the power goes.");
        reasons.add("Costs more than on-grid because of the batteries, and batteries need replacing after some years.");
        return new Recommendation("HYBRID", "Hybrid solar " + kw(solar.kw()) + " with battery backup",
                "Lower bills and power during cuts, from one system.", reasons, solar, backup, null);
    }

    private Recommendation inverterUps(Load load, double cutHours) {
        Backup backup = backup(load, cutHours, load.dutyWatts() * cutHours, 0);
        List<String> reasons = new ArrayList<>();
        reasons.add("Runs your chosen appliances (" + load.watts() + " W) for " + hours(cutHours) + " of power cuts.");
        reasons.add("Batteries charge from the KSEB supply when power is on. No roof or panels needed.");
        reasons.add("Lowest cost way to get backup, but it does not reduce your electricity bill.");
        return new Recommendation("INVERTER_UPS", "Home inverter / UPS " + backup.inverterVa() + " VA",
                "Backup power for your essential appliances during power cuts.", reasons, null, backup, null);
    }

    private Recommendation offGrid(AdviceRequest req, Usage usage, Load load, boolean roofOk, List<String> notes) {
        // Off-grid must work in the worst (monsoon) month, with no grid to fall back on.
        Solar solar = solar(req, usage, usage.sunHoursWorstMonth(), OFF_GRID_RATIO, notes);
        double nightWh = usage.dailyUnits() * 1000 * OFF_GRID_NIGHT_SHARE;
        Load houseLoad = load != null ? load
                : new Load(1000, 1000, 1000); // no list given: size for a small home
        Backup backup = backup(houseLoad, 24 * OFF_GRID_NIGHT_SHARE, nightWh, (int) Math.round(solar.kw() * 1000));
        List<String> reasons = new ArrayList<>();
        reasons.add("With no reliable grid, panels and batteries must supply all " + usage.dailyUnits()
                + " units you use per day.");
        reasons.add("Sized for the monsoon month (" + usage.sunHoursWorstMonth() + " sun hours), so it keeps up all year.");
        reasons.add("Batteries cover the evening and night (about " + Math.round(nightWh) + " Wh).");
        reasons.add("The most expensive option. Choose it only where grid power is not available or not reliable.");
        if (!roofOk) {
            reasons.add("You need about " + solar.roofAreaSqft() + " sq ft of shadow-free space for the panels (roof or ground).");
        }
        if (load == null) {
            notes.add("No appliance list was given, so the off-grid inverter is sized for a small home (1000 W).");
        }
        return new Recommendation("OFF_GRID", "Off-grid solar " + kw(solar.kw()) + " with batteries",
                "Your own power supply, without the KSEB grid.", reasons, solar, backup, null);
    }

    private Recommendation none(double cutHours, Load load, boolean roofOk) {
        List<String> reasons = new ArrayList<>();
        if (cutHours == 0) {
            reasons.add("You have no power cuts, so you do not need backup.");
        } else if (load == null) {
            reasons.add("Choose the appliances you need during power cuts, and we will size an inverter for them.");
        }
        if (!roofOk) {
            reasons.add("Without roof space, rooftop solar is not possible at your home.");
        }
        reasons.add("Saving tips: BLDC fans, LED lights and a 5-star fridge can cut your bill a lot.");
        return new Recommendation("NONE", "No system needed right now",
                "Based on your answers, a solar or backup system would not help much yet.", reasons, null, null, null);
    }

    // ---------------------------------------------------------------- sizing

    private Solar solar(AdviceRequest req, Usage usage, double sunHours, double ratio, List<String> notes) {
        double kw = roundUpHalf(usage.dailyUnits() / (sunHours * ratio));
        kw = Math.max(kw, MIN_SOLAR_KW);
        Integer area = req.roofAreaSqft();
        if (area != null && area > 0) {
            double fits = Math.floor(area * 2.0 / SQFT_PER_KW) / 2.0;
            if (fits >= MIN_SOLAR_KW && fits < kw) {
                addOnce(notes, "Your roof (" + area + " sq ft) fits about " + kw(fits) + ", less than the "
                        + kw(kw) + " needed to cover all your use. The advice uses " + kw(fits) + ".");
                kw = fits;
            }
        }
        if (req.connectedLoadKw() != null && kw > req.connectedLoadKw()) {
            addOnce(notes, "Your connected load is " + req.connectedLoadKw() + " kW. KSEB usually allows solar up to "
                    + "your connected load, so you may need to apply to KSEB to increase it.");
        }
        if (kw > 5 && req.phase() != null && req.phase() == 1) {
            addOnce(notes, "Systems above 5 kW usually need a three-phase connection. Please check with KSEB.");
        }
        int panels = (int) Math.ceil(kw * 1000 / PANEL_WATTS);
        int monthlyGen = (int) Math.round(kw * sunHours * ratio * 30);
        int coverage = usage.monthlyUnits() == 0 ? 100
                : (int) Math.min(100, Math.round(monthlyGen * 100.0 / usage.monthlyUnits()));
        Integer savings = null;
        if (usage.costPerUnit() != null) {
            savings = (int) Math.round(Math.min(monthlyGen, usage.monthlyUnits()) * usage.costPerUnit());
            addOnce(notes, "Savings use your average cost per unit (Rs " + usage.costPerUnit() + "). Fixed charges on "
                    + "the bill stay, so real savings can be a little lower.");
        }
        return new Solar(kw, panels, PANEL_WATTS, (int) Math.round(kw * SQFT_PER_KW), monthlyGen, coverage, savings);
    }

    /** minInverterVa: a hybrid / off-grid inverter must also handle the panels' power. */
    private Backup backup(Load load, double hours, double energyWh, int minInverterVa) {
        double neededVa = Math.max(load.watts() * LOAD_MARGIN, load.startWatts()) / POWER_FACTOR;
        int va = standardSize(Math.max(neededVa, minInverterVa));
        int volts = va <= 1100 ? 12 : va <= 2500 ? 24 : 48;

        int batteries = 0;
        double lithiumKwh = 0;
        if (energyWh > 0) {
            batteries = leadAcidCount(energyWh, volts, BATTERY_AH);
            lithiumKwh = Math.ceil(energyWh / INVERTER_EFFICIENCY / LITHIUM_USABLE / 500.0) * 0.5;
        }
        return new Backup(load.watts(), load.startWatts(), round2(hours), (int) Math.round(energyWh), va, volts,
                batteries, BATTERY_AH, lithiumKwh);
    }

    /**
     * How many 12 V lead-acid batteries of this Ah give energyWh of backup on a bank of this voltage.
     * Always a whole number of series strings (24 V = 2 batteries, 48 V = 4).
     */
    static int leadAcidCount(double energyWh, double bankVolts, int ah) {
        int inSeries = Math.max(1, (int) Math.round(bankVolts / 12));
        double neededWh = energyWh / INVERTER_EFFICIENCY / LEAD_ACID_USABLE;
        int count = (int) Math.ceil(neededWh / (12.0 * ah));
        return Math.max(inSeries, (int) Math.ceil((double) count / inSeries) * inSeries);
    }

    private static int standardSize(double va) {
        for (int size : INVERTER_SIZES_VA) {
            if (size >= va) {
                return size;
            }
        }
        return (int) (Math.ceil(va / 1000.0) * 1000);
    }

    private static Subsidy subsidy(double kw) {
        double first = Math.min(kw, 2);
        double third = Math.max(0, Math.min(kw, 3) - 2);
        int amount = (int) Math.min(SUBSIDY_MAX, Math.round(first * SUBSIDY_PER_KW_FIRST_2 + third * SUBSIDY_THIRD_KW));
        return new Subsidy(amount, "Central subsidy under PM Surya Ghar: Muft Bijli Yojana for on-grid rooftop solar "
                + "on homes, installed by a registered vendor. Rules can change: check pmsuryaghar.gov.in before you buy.");
    }

    // ---------------------------------------------------------------- helpers

    @SafeVarargs
    private static <T> void addIfPresent(List<T> list, T... items) {
        for (T item : items) {
            if (item != null && !list.contains(item)) {
                list.add(item);
            }
        }
    }

    private static void addOnce(List<String> notes, String note) {
        if (!notes.contains(note)) {
            notes.add(note);
        }
    }

    private static double roundUpHalf(double v) {
        return Math.ceil(v * 2) / 2.0;
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    private static String kw(double kw) {
        return (kw == Math.floor(kw) ? String.valueOf((int) kw) : String.format(Locale.ROOT, "%.1f", kw)) + " kW";
    }

    private static String hours(double h) {
        return (h == Math.floor(h) ? String.valueOf((int) h) : String.format(Locale.ROOT, "%.1f", h))
                + (h == 1 ? " hour" : " hours");
    }
}
