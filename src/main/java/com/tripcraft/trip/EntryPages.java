package com.tripcraft.trip;

import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.server.ResponseStatusException;

public final class EntryPages {
    private EntryPages() {
    }

    public static void editable(TripPersistence.View trip) {
        if (!trip.role().canWrite()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (trip.archived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
    }

    public static void ownerEditable(TripPersistence.View trip) {
        if (!trip.isOwner()) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        editable(trip);
    }

    public static String confirm(Model model, TripPersistence.View trip, String section, long id, long version, String title) {
        ownerEditable(trip);
        model.addAttribute("section", section);
        model.addAttribute("entryTitle", title);
        model.addAttribute("version", version);
        model.addAttribute("removePath", "/trips/" + trip.id() + "/" + section + "/" + id + "/remove");
        return "trip/confirm-remove";
    }
}
