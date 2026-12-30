package local.hyprtv.preview.domain;

/** Validated provider reading with explicit age states. All times are Unix seconds. */
public final class WeatherReading {
    public static final long FRESH_SECONDS = 3600;
    public static final long MAX_CACHE_SECONDS = 21600;
    private static final long FUTURE_TOLERANCE_SECONDS = 300;
    public final double temperature;
    public final int code;
    public final boolean isDay;
    public final long observedAt;
    public WeatherReading(double temperature, int code, boolean isDay, long observedAt) {
        if (!Double.isFinite(temperature) || temperature < -100 || temperature > 60 || !validCode(code) || observedAt <= 0)
            throw new IllegalArgumentException("Invalid weather reading");
        this.temperature = temperature; this.code = code; this.isDay = isDay; this.observedAt = observedAt;
    }
    /** Short Spanish label for a valid WMO code. */
    public static String describe(int code) {
        if (code == 0) return "Despejado";
        if (code <= 3) return code == 3 ? "Nublado" : "Parcialmente nublado";
        if (code <= 48) return "Niebla";
        if (code >= 95) return "Tormenta";
        if (code >= 71 && code <= 77 || code == 85 || code == 86) return "Nieve";
        return "Lluvia";
    }
    public static boolean validCode(int code) {
        switch (code) {
            case 0: case 1: case 2: case 3: case 45: case 48: case 51: case 53: case 55:
            case 56: case 57: case 61: case 63: case 65: case 66: case 67: case 71: case 73:
            case 75: case 77: case 80: case 81: case 82: case 85: case 86: case 95: case 96: case 99: return true;
            default: return false;
        }
    }
    public String ageState(long now) {
        long age = now - observedAt;
        if (age < -FUTURE_TOLERANCE_SECONDS || age > MAX_CACHE_SECONDS) return "unavailable";
        return age > FRESH_SECONDS ? "stale" : "ready";
    }
    public long nextRefreshDelayMs(long nowSeconds, long refreshMs) {
        long ageSeconds = nowSeconds - observedAt;
        if (ageSeconds < -FUTURE_TOLERANCE_SECONDS) return 0;
        if (ageSeconds < 0) return refreshMs;
        long remainingMs = refreshMs - ageSeconds * 1000L;
        return remainingMs > 0 ? remainingMs : 0;
    }
}
