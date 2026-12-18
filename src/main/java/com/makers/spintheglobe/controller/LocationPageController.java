
package com.makers.spintheglobe.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@Controller
public class LocationPageController {

    @GetMapping("/locations/{location}")
    public String locationPage(@PathVariable String location) {
        return "locations/" + location;
    }
}
