package com.example.ratelimiter.repository;

import com.example.ratelimiter.entity.ApiKey;
import com.example.ratelimiter.entity.Application;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApiKeyRepository extends JpaRepository<ApiKey, Long> {
	@Modifying
	@Query("delete from ApiKey k where k.application.owner.id = :ownerId")
	void deleteByOwnerId(Long ownerId);
	Optional<ApiKey> findByKeyHashAndActive(String keyHash, Boolean active);
	Optional<ApiKey> findByKeyHashAndApplicationAndActive(String keyHash, Application application, Boolean active);
	List<ApiKey> findByApplicationAndActive(Application application, Boolean active);
	Optional<ApiKey> findByIdAndApplication(Long id, Application application);
}
