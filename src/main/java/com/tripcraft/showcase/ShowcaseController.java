package com.tripcraft.showcase;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ShowcaseController {

    private final SampleItineraryService samples;

    public ShowcaseController(SampleItineraryService samples) {
        this.samples = samples;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("trip", samples.getItinerary());
        return "showcase/home";
    }

    @GetMapping("/sample-itinerary")
    public String sample(Model model) {
        model.addAttribute("trip", samples.getItinerary());
        return "showcase/sample";
    }
}
