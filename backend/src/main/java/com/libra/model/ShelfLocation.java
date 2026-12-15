package com.libra.model;

import java.util.Objects;

/**
 * Immutable value object representing a book's physical shelf location inside the library.
 */
public final class ShelfLocation {

    private String floor;
    private String rack;
    private String shelf;

    protected ShelfLocation() {
    }

    public ShelfLocation(String floor, String rack, String shelf) {
        this.floor = normalizeRequired(floor, "Floor");
        this.rack = normalizeRequired(rack, "Rack");
        this.shelf = normalizeRequired(shelf, "Shelf");
    }

    private static String normalizeRequired(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " must not be blank.");
        }
        return value.trim();
    }

    public String getFloor() {
        return floor;
    }

    public String getRack() {
        return rack;
    }

    public String getShelf() {
        return shelf;
    }

    public String formatCoordinates() {
        return "Floor " + floor + " · Rack " + rack + " · Shelf " + shelf;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof ShelfLocation that)) {
            return false;
        }
        return Objects.equals(floor, that.floor)
                && Objects.equals(rack, that.rack)
                && Objects.equals(shelf, that.shelf);
    }

    @Override
    public int hashCode() {
        return Objects.hash(floor, rack, shelf);
    }
}
