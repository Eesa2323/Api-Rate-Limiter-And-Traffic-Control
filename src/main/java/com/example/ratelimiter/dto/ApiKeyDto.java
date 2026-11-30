package com.example.ratelimiter.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiKeyDto {
	private Long id;
	private Long applicationId;
	private String name;
	private Boolean active;
	private String createdAt;
	private String lastUsedAt;
}
