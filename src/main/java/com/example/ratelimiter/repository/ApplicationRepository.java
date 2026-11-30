package com.example.ratelimiter.repository;

import com.example.ratelimiter.entity.Application;
import com.example.ratelimiter.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import java.util.List;
import java.util.Optional;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, Long> {
	@Modifying
	@Query("delete from Application a where a.owner.id = :ownerId")
	void deleteByOwnerId(Long ownerId);
	List<Application> findByOwnerAndActive(User owner, Boolean active);
	Optional<Application> findByIdAndOwner(Long id, User owner);
}
