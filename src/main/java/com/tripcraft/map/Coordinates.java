package com.tripcraft.map;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record Coordinates(double latitude, double longitude) {
    public Coordinates {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || Math.abs(latitude) > 90 || Math.abs(longitude) > 180) {
            throw new IllegalArgumentException("Enter latitude from −90 to 90 and longitude from −180 to 180.");
        }
        latitude = rounded(latitude);
        longitude = rounded(longitude);
    }

    public static Coordinates optional(BigDecimal latitude, BigDecimal longitude) {
        if (latitude == null && longitude == null) {
            return null;
        }
        if (latitude == null || longitude == null || latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0
                || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new IllegalArgumentException("Enter both coordinates within the valid latitude and longitude ranges.");
        }
        return new Coordinates(latitude.doubleValue(), longitude.doubleValue());
    }

    public double kilometersTo(Coordinates other) {
        double deltaLat = Math.toRadians(other.latitude - latitude);
        double deltaLon = Math.toRadians(other.longitude - longitude);
        double a = Math.pow(Math.sin(deltaLat / 2), 2) + Math.cos(Math.toRadians(latitude))
                * Math.cos(Math.toRadians(other.latitude)) * Math.pow(Math.sin(deltaLon / 2), 2);
        return 6371.0088 * 2 * Math.asin(Math.sqrt(Math.clamp(a, 0, 1)));
    }

    private static double rounded(double coordinate) {
        return BigDecimal.valueOf(coordinate).setScale(6, RoundingMode.HALF_UP).doubleValue();
    }
}
