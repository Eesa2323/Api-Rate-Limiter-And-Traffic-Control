package com.example.ratelimiter.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import com.example.ratelimiter.entity.User;
import java.util.Collection;
import java.util.Collections;

public class UserPrincipal implements UserDetails {
	private final Long id;
	private final String email;
	private final String password;
	private final Boolean active;

	public UserPrincipal(Long id, String email, String password, Boolean active) {
		this.id = id;
		this.email = email;
		this.password = password;
		this.active = active;
	}

	public static UserPrincipal create(User user) {
		return new UserPrincipal(user.getId(), user.getEmail(), user.getPasswordHash(), user.getActive());
	}

	public Long getId() {
		return id;
	}

	@Override
	public String getUsername() {
		return email;
	}

	@Override
	public String getPassword() {
		return password;
	}

	@Override
	public Collection<? extends GrantedAuthority> getAuthorities() {
		return Collections.emptyList();
	}

	@Override
	public boolean isAccountNonExpired() {
		return true;
	}

	@Override
	public boolean isAccountNonLocked() {
		return true;
	}

	@Override
	public boolean isCredentialsNonExpired() {
		return true;
	}

	@Override
	public boolean isEnabled() {
		return active != null && active;
	}
}
