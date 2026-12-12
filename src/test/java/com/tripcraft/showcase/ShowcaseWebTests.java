package com.tripcraft.showcase;

import java.util.Locale;
import java.util.Map;

import jakarta.servlet.RequestDispatcher;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.DispatcherServlet;
import org.springframework.web.servlet.ViewResolver;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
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

    @Autowired
    @Qualifier("thymeleafViewResolver")
    private ViewResolver thymeleaf;

    @Autowired
    private WebApplicationContext webContext;

    @Test
    void browserPolicyAllowsLocalAssetsAndBlocksEmbedding() throws Exception {
        mvc.perform(get("/").secure(true))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("worker-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("https://tile.openstreetmap.org")))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=")));
    }

    @Test
    void homeRendersTheTripPreviewAndLinksToTheFullSample() throws Exception {
        var trip = samples.getItinerary();

        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("showcase/home"))
                .andExpect(model().attribute("trip", trip))
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
                .andExpect(content().string(containsString(trip.destination())))
                .andExpect(content().string(containsString("₹15,000")))
                .andExpect(content().string(containsString("₹10,500")))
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
                .andExpect(content().string(containsString("₹9,000")))
                .andExpect(content().string(containsString("₹10,500")))
                .andExpect(content().string(containsString("₹5,000")))
                .andExpect(content().string(containsString("₹1,000")))
                .andExpect(content().string(containsString("Guesthouse payment")))
                .andExpect(content().string(containsString("₹4,500")));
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

    @ParameterizedTest
    @ValueSource(strings = {"/unimplemented-tripcraft-route", "/actuator/beans", "/actuator/heapdump",
            "/actuator/loggers", "/actuator/mappings", "/actuator/health/readiness"})
    void unavailableRoutesReturnNotFound(String path) throws Exception {
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/sample-itinerary"})
    void showcaseRejectsWriteMethods(String path) throws Exception {
        for (HttpMethod method : new HttpMethod[] {HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE}) {
            mvc.perform(request(method, path)).andExpect(status().isMethodNotAllowed());
        }
    }

    @Test
    void errorResponseOmitsExceptionDetailsEvenWhenRequested() throws Exception {
        var exception = new IllegalStateException("Internal diagnostic marker");

        mvc.perform(get("/error").accept(MediaType.APPLICATION_JSON)
                        .param("trace", "true").param("message", "true")
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500)
                        .requestAttr(RequestDispatcher.ERROR_EXCEPTION, exception)
                        .requestAttr(RequestDispatcher.ERROR_MESSAGE, exception.getMessage()))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(not(containsString("Internal diagnostic marker"))))
                .andExpect(content().string(not(containsString("IllegalStateException"))))
                .andExpect(content().string(not(containsString("\"trace\""))))
                .andExpect(content().string(not(containsString("\"message\""))));
    }

    @Test
    void pageRendersUnexpectedTripTextAsText() throws Exception {
        var trip = samples.getItinerary();
        var scenario = new SampleItinerary("<b>Preview & sample</b>", trip.destination(), trip.startDate(),
                trip.endDate(), trip.description(), trip.coverImage(), trip.countryCode(), trip.budget(),
                trip.days(), trip.stay(), trip.journeys(), trip.payments());
        var request = new MockHttpServletRequest(webContext.getServletContext(), "GET", "/sample-itinerary");
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, webContext);
        var response = new MockHttpServletResponse();
        var sampleView = thymeleaf.resolveViewName("showcase/sample", Locale.US);

        assertThat(sampleView).isNotNull();
        sampleView.render(Map.of("trip", scenario), request, response);

        assertThat(response.getContentAsString()).contains("&lt;b&gt;Preview &amp; sample&lt;/b&gt;")
                .doesNotContain("<b>Preview & sample</b>");
    }

    @ParameterizedTest
    @ValueSource(strings = {"showcase/home", "showcase/sample"})
    void internationalFixtureUsesUsdOnBothViews(String viewName) throws Exception {
        var request = new MockHttpServletRequest(webContext.getServletContext(), "GET", "/sample-itinerary");
        request.setAttribute(DispatcherServlet.WEB_APPLICATION_CONTEXT_ATTRIBUTE, webContext);
        var response = new MockHttpServletResponse();
        var view = thymeleaf.resolveViewName(viewName, Locale.JAPAN);

        assertThat(view).isNotNull();
        view.render(Map.of("trip", InternationalSample.itinerary()), request, response);
        assertThat(response.getContentAsString()).contains("USD", "$300", "$210").doesNotContain("₹");
    }

    @ParameterizedTest
    @CsvSource({
            "/css/tripcraft.css,text/css",
            "/css/itinerary.css,text/css",
            "/js/navigation.js,text/javascript",
            "/js/theme.js,text/javascript",
            "/images/tripcraft.svg,image/svg+xml",
            "/fonts/inter.woff2,font/woff2",
            "/fonts/jakarta.woff2,font/woff2",
            "/images/jaipur.jpg,image/jpeg",
            "/images/jaipur-small.jpg,image/jpeg",
            "/images/kyoto.jpg,image/jpeg",
            "/images/venice.jpg,image/jpeg"
    })
    void servesLocalAssetsWithExpectedMediaTypes(String path, String type) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(type));
    }
}
