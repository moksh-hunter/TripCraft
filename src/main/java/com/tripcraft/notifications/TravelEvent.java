package com.tripcraft.notifications;

/** Local domain event. A transactional listener stores the authorized inbox entries. */
public record TravelEvent(Kind kind, String key, Long trip, long actor, Long recipient) {
    public enum Kind {
        INVITATION("Trip invitation", "Review the invitation in your inbox.", null),
        MEMBER_JOINED("Member joined", "An invitation was accepted.", "group"),
        MEMBERSHIP_CHANGED("Membership changed", "Trip membership or permissions changed.", "group"),
        ITINERARY_CHANGED("Itinerary changed", "An itinerary activity was updated.", "itinerary"),
        SHARED_EXPENSE("Shared expense", "A group expense was recorded or updated.", "settlements"),
        SETTLEMENT_RECORDED("Reimbursement recorded", "Review the recorded reimbursement in the group ledger.", "settlements"),
        SETTLEMENT_REVERSED("Reimbursement reversed", "A recorded reimbursement was reversed.", "settlements"),
        TRIP_START("Trip reminder", "Your trip starts tomorrow in its destination time zone.", "");

        private final String title;
        private final String message;
        private final String section;
        Kind(String title, String message, String section) { this.title = title; this.message = message; this.section = section; }
        public String getTitle() { return title; }
        public String getMessage() { return message; }
        public String getSection() { return section; }
    }
}
