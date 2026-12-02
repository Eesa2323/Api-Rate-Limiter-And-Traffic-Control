package com.example.ratelimiter.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/demo")
public class DemoController {

	@GetMapping("/weather")
	public Map<String, Object> weather() {
		return Map.of("city", "London", "temperatureC", 18, "condition", "Cloudy");
	}
}
