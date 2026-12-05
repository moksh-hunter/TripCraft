# Recovered showcase tests

These two files preserve the interrupted Phase 1 QA contribution byte for byte. Move them into the corresponding package under `src/test/java` once both showcase routes, the Thymeleaf views and the immutable sample service exist. Review the Boot MVC test starter at that point.

- `SampleItineraryServiceTests.java` specifies three cases covering dates and nights, immutable nested lists, and exact USD budget arithmetic.
- `ShowcaseWebTests.java` specifies seven cases covering view names, the `trip` model, rendered content, public health and four unavailable management paths.

Both classes depend on the future sample service. Phase 1A runs the separate application context test. A live HTTP smoke check covers the health configuration independently of these deferred cases.
