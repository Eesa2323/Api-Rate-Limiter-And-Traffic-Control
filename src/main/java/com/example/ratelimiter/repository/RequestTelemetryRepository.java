package com.example.ratelimiter.repository;

import com.example.ratelimiter.entity.RequestTelemetry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface RequestTelemetryRepository extends JpaRepository<RequestTelemetry, Long> {
	@Modifying
	@Query("delete from RequestTelemetry t where t.apiKey.id in (select k.id from ApiKey k where k.application.owner.id = :ownerId)")
	void deleteByOwnerId(Long ownerId);
	List<RequestTelemetry> findByApiKeyIdOrderByCreatedAtDesc(Long apiKeyId);
	
	@Query("SELECT rt FROM RequestTelemetry rt WHERE rt.apiKey.application.owner.id = :ownerId AND rt.createdAt >= :since ORDER BY rt.createdAt DESC")
	List<RequestTelemetry> findRecentRequests(Long ownerId, LocalDateTime since);
	
	@Query("SELECT rt FROM RequestTelemetry rt WHERE rt.apiKey.application.owner.id = :ownerId AND rt.clientIp = :ip AND rt.createdAt >= :since ORDER BY rt.createdAt DESC")
	List<RequestTelemetry> findRequestsByIp(Long ownerId, String ip, LocalDateTime since);
}
