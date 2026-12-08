package com.tripcraft.logistics;

enum BookingState {
    PLANNED("Planned"), BOOKED("Booked"), CANCELLED("Cancelled");

    private final String label;

    BookingState(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
