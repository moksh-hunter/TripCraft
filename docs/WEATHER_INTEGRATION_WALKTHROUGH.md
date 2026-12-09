# Weather integration walkthrough

[WeatherController](../src/main/java/com/tripcraft/weather/WeatherController.java) reads an owned trip and local date. It chooses destination coordinates first and otherwise the first geocoded activity for the selected day. Today and the next six days are calculated in the trip's time zone. A forecast is requested only when the traveler checks a day within that window and coordinates exist.

[WeatherProvider](../src/main/java/com/tripcraft/weather/WeatherProvider.java) separates forecast data from the adapter. [OpenMeteoWeather](../src/main/java/com/tripcraft/weather/OpenMeteoWeather.java) requests daily minimum and maximum temperatures, maximum precipitation probability and wind speed, weather codes and current temperature. Latitude and longitude are rounded to 0.01° and sent with the trip's IANA timezone. Invalid date order, impossible values and overlarge series are rejected. Missing values render as unavailable. Icons follow the documented condition descriptions.

[ProviderHttp](../src/main/java/com/tripcraft/integration/ProviderHttp.java) uses Spring RestClient with a JDK transport, HTTPS origins, no redirects, a two-second connection timeout, a four-second read timeout and a one-MiB successful response cap. HTTP response bodies and credentials are kept out of UI error messages. Owner-scoped database reads finish before the provider call.

[ProviderCache](../src/main/java/com/tripcraft/integration/ProviderCache.java) limits each adapter to one in-flight request, a minimum request interval, a per-process daily cap and 128 cached entries at most. Open-Meteo entries are fresh for 20 minutes. A failed refresh can return a visibly stale snapshot up to three hours old. The timestamp is the fetch time. The cache honors bounded Retry-After on 429/503, uses 60 seconds for an absent or malformed value and performs no automatic retries. These are independent process limits. A multi-instance installation needs coordinated quota management.

[WeatherAdvisories](../src/main/java/com/tripcraft/weather/WeatherAdvisories.java) flags likely rain for outdoor plans, high temperature, strong winds and incomplete inputs. Review official alerts separately for hazardous conditions. The rules leave itinerary entries untouched. Commercial deployments must keep this hosted adapter disabled.

[Provider policies and configuration](API_STRATEGY.md#phase-810-provider-configuration)
