# Itinerary walkthrough

The itinerary takes the selected trip-local date from the URL. The default is the trip's first date. There is no day table. The day selector and previous/next links use the trip date range, while a daily query loads activities in display order. Titles, notes and location text are escaped in the view. [Activity controller](../src/main/java/com/tripcraft/itinerary/ActivityController.java) · [Itinerary template](../src/main/resources/templates/itinerary/index.html)

```mermaid
sequenceDiagram
    Browser->>ActivityController: POST form with CSRF and observed version
    ActivityController->>ActivityService: Authenticated owner, trip and form
    ActivityService->>TripScope: Lock owned active trip
    ActivityService->>ActivityRepository: Scope by owner, parent and entry
    ActivityService->>Activity: Check date, time, amount, status and version
    ActivityService-->>Browser: Redirect to the active day
```

An activity has a date, positive same-day local duration, category, location, priority, status, notes and estimated cost. Moving it to another trip day puts it at the end of that day. Reordering swaps neighboring display positions under the trip lock. Times retain their scheduled meaning when the display order changes. Enter whole-minute times. Ambiguous and nonexistent endpoint times are rejected. Activities cannot cross midnight. Adjacent activities are valid. An overlap between non-skipped activities is a warning, and skipped activities are excluded from the daily estimate. [Activity entity](../src/main/java/com/tripcraft/itinerary/Activity.java) · [Activity service](../src/main/java/com/tripcraft/itinerary/ActivityService.java)

The trip lock serializes activity edits with changes to the trip dates, zone, currency and archive state. Each mutable row also has an optimistic version. A foreign or mismatched child returns the same 404 as a missing child. Removal requires a CSRF-protected confirmation, and linked payments retain their original source label. [Trip scope](../src/main/java/com/tripcraft/trip/TripScope.java) · [Flyway V3](../src/main/resources/db/migration/V3__add_core_trip_records.sql)
