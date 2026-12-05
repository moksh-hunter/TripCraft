package com.tripcraft.showcase;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class ShowcaseWebTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private SampleItineraryService samples;

    @Test
    void homeRendersTheTripPreviewAndLinksToTheFullSample() throws Exception {
        var trip = samples.getItinerary();

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("showcase/home"))
                .andExpect(model().attribute("trip", trip))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString(trip.destination())))
                .andExpect(content().string(containsString("href=\"/sample-itinerary\"")));
    }

    @Test
    void sampleRendersDayActivitiesAndTheReturnLink() throws Exception {
        var trip = samples.getItinerary();
        var result = mvc.perform(get("/sample-itinerary"))
                .andExpect(status().isOk())
                .andExpect(view().name("showcase/sample"))
                .andExpect(model().attribute("trip", trip))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString("href=\"/\"")));

        for (var day : trip.days()) {
            for (var activity : day.activities()) {
                result.andExpect(content().string(containsString(activity.title())));
            }
        }
    }

    @Test
    void workspaceRendersDistinctBalancesAndTravelDetails() throws Exception {
        mvc.perform(get("/sample-itinerary"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Read-only sample trip")))
                .andExpect(content().string(containsString("href=\"#itinerary\"")))
                .andExpect(content().string(containsString("href=\"#budget\"")))
                .andExpect(content().string(containsString("aria-labelledby=\"trip-estimated\"")))
                .andExpect(content().string(containsString("aria-labelledby=\"trip-actual\"")))
                .andExpect(content().string(containsString("180.00 USD")))
                .andExpect(content().string(containsString("210.00 USD")))
                .andExpect(content().string(containsString("100.00 USD")))
                .andExpect(content().string(containsString("20.00 USD")))
                .andExpect(content().string(containsString("Guesthouse payment")))
                .andExpect(content().string(containsString("90.00 USD")));
    }

    @Test
    void publicHealthReturnsOnlyStatus() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"status":"UP"}
                        """, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/configprops", "/actuator/metrics"})
    void operationalEndpointsArePrivate(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }
}
