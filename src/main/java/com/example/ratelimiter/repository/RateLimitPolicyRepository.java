package com.example.ratelimiter.repository;

import com.example.ratelimiter.entity.RateLimitPolicy;
import com.example.ratelimiter.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import java.util.List;
import java.util.Optional;

@Repository
public interface RateLimitPolicyRepository extends JpaRepository<RateLimitPolicy, Long> {
	@Modifying
	@Query("delete from RateLimitPolicy p where p.application.owner.id = :ownerId")
	void deleteByOwnerId(Long ownerId);
	List<RateLimitPolicy> findByApplicationAndActive(Application application, Boolean active);
	Optional<RateLimitPolicy> findByIdAndApplication(Long id, Application application);
	List<RateLimitPolicy> findByApplicationAndEndpointPatternAndActive(Application application, String endpointPattern, Boolean active);
}
