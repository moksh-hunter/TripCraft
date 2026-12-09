# Map Explorer walkthrough

Start with [MapController](../src/main/java/com/tripcraft/map/MapController.java), [MapLocations](../src/main/java/com/tripcraft/map/MapLocations.java) and the [map template](../src/main/resources/templates/map/index.html). The day selector limits activities to the selected itinerary date. Destination, stay and transportation endpoint locations remain available for context. The keyboard-accessible list can focus a Leaflet marker, and selecting a marker opens its corresponding entry. Browser map results are plotted from stored coordinates even when tiles are disabled.

## Writing coordinates

Latitude runs from −90 to +90 and longitude from −180 to +180. Both values must exist together or both be blank. Java checks exact decimal bounds before rounding to six places. The database independently enforces paired values and ranges. The write scopes to the signed-in owner's trip, acquires the same trip lock as the itinerary, checks the entry's optimistic version and updates the coordinates and audit columns. Existing location text is preserved. Neither migration nor page loading geocodes old records.

## Place discovery

Explicit search calls a private Nominatim-compatible /search endpoint. Explicit nearby discovery calls a private Overpass-compatible endpoint for named nodes within 1.5 km. Categories cover attractions, restaurants, lodging, transport and essential services. Returned place names and coordinates can be previewed, transferred into the chosen location form and reviewed before saving. Provider text goes through Thymeleaf escaping and DOM textContent. Coverage comes from the operator's dataset. Hours, availability, ratings, dietary suitability and emergency access require independent information.

## Distance and road routes

[TripRoutes](../src/main/java/com/tripcraft/map/TripRoutes.java) calculates the Haversine distance using latitude and longitude in radians. The central angle is 2 × asin(sqrt(a)), where a combines squared half-angle differences and the product of the latitude cosines. Multiplying by the mean Earth radius yields approximate distance in kilometers. Only consecutive activities with both endpoints known contribute. The map labels partial distances and shows no estimated duration from this fallback.

Road routing submits two to twenty complete activity coordinates, in saved order, to a private OpenRouteService-compatible endpoint for walking, cycling or driving. A validated GeoJSON LineString uses longitude first. TripCraft converts meters to kilometers and seconds to minutes. Road travel times are estimates. Routing does not reorder the itinerary or use traffic predictions.

[Provider policies and configuration](API_STRATEGY.md#phase-810-provider-configuration)
