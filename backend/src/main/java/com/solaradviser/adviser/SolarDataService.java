package com.solaradviser.adviser;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

/**
 * Sunlight for each Kerala district, from the free NASA POWER API (no key needed).
 * "Sun hours" = kWh of sunlight per m2 per day, which is the same as hours of full sun per day.
 * Results are kept in memory, so NASA is asked at most once per district while the backend runs.
 */
@Service
public class SolarDataService {

    /** annual: average sun hours per day over the year. worstMonth: the lowest month (monsoon). */
    public record SunData(String district, double annual, double worstMonth, String source) {}

    record District(String name, double lat, double lon) {}

    // District headquarters (approximate). Order is the north-to-south order customers know.
    static final List<District> DISTRICTS = List.of(
            new District("Kasaragod", 12.50, 74.99),
            new District("Kannur", 11.87, 75.37),
            new District("Wayanad", 11.61, 76.08),
            new District("Kozhikode", 11.26, 75.78),
            new District("Malappuram", 11.07, 76.07),
            new District("Palakkad", 10.78, 76.65),
            new District("Thrissur", 10.53, 76.21),
            new District("Ernakulam", 9.98, 76.28),
            new District("Idukki", 9.85, 76.97),
            new District("Kottayam", 9.59, 76.52),
            new District("Alappuzha", 9.50, 76.34),
            new District("Pathanamthitta", 9.26, 76.79),
            new District("Kollam", 8.89, 76.61),
            new District("Thiruvananthapuram", 8.52, 76.94));

    // Used only when NASA cannot be reached: a careful (lower) value for Kerala, clearly labelled as such.
    private static final double FALLBACK_ANNUAL = 4.8;
    private static final double FALLBACK_WORST_MONTH = 3.8;

    private static final String NASA_URL = "https://power.larc.nasa.gov/api/temporal/climatology/point"
            + "?parameters=ALLSKY_SFC_SW_DWN&community=RE&longitude={lon}&latitude={lat}&format=JSON";

    private static final List<String> MONTHS =
            List.of("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC");

    private static final Logger log = LoggerFactory.getLogger(SolarDataService.class);

    private final RestClient http;
    private final Map<String, SunData> cache = new ConcurrentHashMap<>();

    public SolarDataService() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build());
        factory.setReadTimeout(Duration.ofSeconds(15));
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    public List<String> districtNames() {
        return DISTRICTS.stream().map(District::name).toList();
    }

    public boolean isDistrict(String name) {
        return find(name) != null;
    }

    public SunData sunFor(String districtName) {
        District d = find(districtName);
        if (d == null) {
            throw new IllegalArgumentException("Unknown district " + districtName);
        }
        SunData cached = cache.get(d.name());
        if (cached != null) {
            return cached;
        }
        try {
            SunData fresh = fetch(d);
            cache.put(d.name(), fresh);
            return fresh;
        } catch (RuntimeException e) {
            log.warn("NASA POWER not reachable for {}: {}", d.name(), e.toString());
            // Not cached, so the next request tries NASA again.
            return new SunData(d.name(), FALLBACK_ANNUAL, FALLBACK_WORST_MONTH,
                    "Typical Kerala value (NASA POWER could not be reached just now)");
        }
    }

    @SuppressWarnings("unchecked")
    private SunData fetch(District d) {
        Map<String, Object> body = http.get().uri(NASA_URL, Map.of("lat", d.lat(), "lon", d.lon()))
                .retrieve().body(Map.class);
        Map<String, Object> properties = (Map<String, Object>) body.get("properties");
        Map<String, Object> parameter = (Map<String, Object>) properties.get("parameter");
        Map<String, Object> values = new LinkedHashMap<>((Map<String, Object>) parameter.get("ALLSKY_SFC_SW_DWN"));
        double annual = ((Number) values.get("ANN")).doubleValue();
        double worst = MONTHS.stream().mapToDouble(m -> ((Number) values.get(m)).doubleValue()).min().orElseThrow();
        if (annual <= 0 || annual > 12 || worst <= 0) {
            throw new IllegalStateException("Unexpected NASA values " + values);
        }
        return new SunData(d.name(), round2(annual), round2(worst), "NASA POWER (long-term average)");
    }

    private static District find(String name) {
        if (name == null) {
            return null;
        }
        return DISTRICTS.stream().filter(d -> d.name().equalsIgnoreCase(name.trim())).findFirst().orElse(null);
    }

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }
}
