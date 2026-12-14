package com.solaradviser.adviser;

import java.util.List;
import java.util.Optional;

/**
 * Typical home appliances for sizing backup (UPS / inverter / batteries).
 * watts: typical running power. duty: share of the time it runs during a power cut (a fridge switches on and off).
 * motor: has a motor or compressor that pulls about 3x its power for a moment when it starts.
 */
public final class Appliances {

    public record Appliance(String key, String name, int watts, double duty, boolean motor) {}

    public static final List<Appliance> ALL = List.of(
            new Appliance("led-bulb", "LED bulb", 9, 1.0, false),
            new Appliance("tube-light", "LED tube light", 20, 1.0, false),
            new Appliance("fan", "Ceiling fan", 75, 1.0, false),
            new Appliance("bldc-fan", "BLDC ceiling fan (energy saving)", 30, 1.0, false),
            new Appliance("tv", "TV (LED)", 100, 1.0, false),
            new Appliance("wifi", "Wi-Fi router", 15, 1.0, false),
            new Appliance("laptop", "Laptop", 65, 1.0, false),
            new Appliance("desktop", "Desktop computer", 200, 1.0, false),
            new Appliance("fridge", "Fridge", 150, 0.5, true),
            new Appliance("mixer", "Mixer grinder", 500, 0.05, true),
            new Appliance("washing-machine", "Washing machine", 500, 0.3, true),
            new Appliance("pump-half", "Water pump (0.5 HP)", 375, 0.1, true),
            new Appliance("pump-one", "Water pump (1 HP)", 750, 0.1, true),
            new Appliance("iron", "Iron box", 1000, 0.1, false),
            new Appliance("microwave", "Microwave oven", 1200, 0.05, false),
            new Appliance("ac-1ton", "AC (1 ton)", 1000, 0.8, true),
            new Appliance("ac-1-5ton", "AC (1.5 ton)", 1500, 0.8, true));

    private Appliances() {
    }

    public static Optional<Appliance> byKey(String key) {
        return ALL.stream().filter(a -> a.key().equals(key)).findFirst();
    }
}
