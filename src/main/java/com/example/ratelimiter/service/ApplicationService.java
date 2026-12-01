package com.example.ratelimiter.service;

import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.User;
import com.example.ratelimiter.repository.ApplicationRepository;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ApplicationService {

	private final ApplicationRepository applicationRepository;

	public ApplicationService(ApplicationRepository applicationRepository) {
		this.applicationRepository = applicationRepository;
	}

	public Application createApplication(User owner, String name, String description, String baseTargetUrl) {
		Application app = new Application();
		app.setOwner(owner);
		app.setName(name);
		app.setDescription(description);
		app.setBaseTargetUrl(baseTargetUrl);
		app.setActive(true);
		app.setCreatedAt(LocalDateTime.now());

		return applicationRepository.save(app);
	}

	public List<Application> getUserApplications(User owner) {
		return applicationRepository.findByOwnerAndActive(owner, true);
	}

	public Application getApplication(Long appId, User owner) {
		return applicationRepository.findByIdAndOwner(appId, owner)
			.orElseThrow(() -> new IllegalArgumentException("Application not found"));
	}

	public Application updateApplication(Long appId, User owner, String name, String description, String baseTargetUrl) {
		Application app = getApplication(appId, owner);
		if (name != null) app.setName(name);
		if (description != null) app.setDescription(description);
		if (baseTargetUrl != null) app.setBaseTargetUrl(baseTargetUrl);
		app.setUpdatedAt(LocalDateTime.now());

		return applicationRepository.save(app);
	}

	public void deleteApplication(Long appId, User owner) {
		Application app = getApplication(appId, owner);
		// Deactivate instead of deleting so related history remains available.
		app.setActive(false);
		app.setUpdatedAt(LocalDateTime.now());
		applicationRepository.save(app);
	}
}
