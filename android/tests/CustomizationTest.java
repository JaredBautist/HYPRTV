import java.util.Arrays;
import local.hyprtv.preview.domain.WeatherReading;
import local.hyprtv.preview.domain.FavoritesPolicy;

public final class CustomizationTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    public static void main(String[] args) {
        long now = 1793200000L;
        WeatherReading reading = new WeatherReading(28.5, 2, true, now);
        check(reading.ageState(now + 300).equals("ready"));
        check(reading.ageState(now + 7200).equals("stale"));
        check(reading.ageState(now + 25000).equals("unavailable"));
        check(reading.ageState(now - 900).equals("unavailable"));
        long refreshMs = 30 * 60 * 1000L;
        check(reading.nextRefreshDelayMs(now + 600, refreshMs) == 20 * 60 * 1000L);
        check(reading.nextRefreshDelayMs(now + 1800, refreshMs) == 0L);
        check(reading.nextRefreshDelayMs(now - 15, refreshMs) == refreshMs);
        check(reading.nextRefreshDelayMs(now - 900, refreshMs) == 0L);
        boolean rejected = false;
        try { new WeatherReading(Double.NaN, 2, true, now); } catch (IllegalArgumentException expected) { rejected = true; }
        check(rejected);
        check(FavoritesPolicy.validate(Arrays.asList("app.second", "app.first"), Arrays.asList("app.first", "app.second")).get(0).equals("app.second"));
        for (java.util.List<String> invalid : Arrays.asList(Arrays.asList("missing"), Arrays.asList("app.first", "app.first"))) {
            rejected = false;
            try { FavoritesPolicy.validate(invalid, Arrays.asList("app.first")); } catch (IllegalArgumentException expected) { rejected = true; }
            check(rejected);
        }
        check(WeatherReading.describe(0).equals("Despejado") && WeatherReading.describe(3).equals("Nublado") && WeatherReading.describe(61).equals("Lluvia") && WeatherReading.describe(95).equals("Tormenta"));
        System.out.println("Weather age/invalid input and favorite availability/order checks passed.");
    }
}
