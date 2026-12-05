# Recovered showcase tests

These two files preserve the interrupted Phase 1 QA contribution byte for byte. Phase 1B copied both classes into the corresponding package under `src/test/java` and added Boot's MVC test starter.

- `SampleItineraryServiceTests.java` specifies three cases covering dates and nights, immutable nested lists, and exact USD budget arithmetic.
- `ShowcaseWebTests.java` specifies seven cases covering view names, the `trip` model, rendered content, public health and four unavailable management paths.

All ten cases exercise the Phase 1B showcase and health contracts. The separate application context test remains active.
