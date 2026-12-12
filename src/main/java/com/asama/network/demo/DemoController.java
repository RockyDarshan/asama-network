package com.asama.network.demo;

import com.asama.network.dto.DemoResponse;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

    private final DemoService demoService;

    public DemoController(DemoService demoService) {
        this.demoService = demoService;
    }

    /** Public on purpose (no API key): one command that shows the whole system working. */
    @PostMapping("/diwali")
    public DemoResponse diwali() {
        return demoService.runDiwaliScenario();
    }
}
