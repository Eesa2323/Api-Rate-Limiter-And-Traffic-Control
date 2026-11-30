package com.example.ratelimiter.dto;

import com.example.ratelimiter.entity.Application;
import java.time.LocalDateTime;

public record ApplicationDto(Long id, String name, String description, String baseTargetUrl,
		String environment, Boolean active, LocalDateTime createdAt, LocalDateTime updatedAt) {
	public static ApplicationDto from(Application app) {
		return new ApplicationDto(app.getId(), app.getName(), app.getDescription(), app.getBaseTargetUrl(),
			app.getEnvironment(), app.getActive(), app.getCreatedAt(), app.getUpdatedAt());
	}
}
