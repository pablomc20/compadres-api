package com.compadres.auth.service;

import com.compadres.auth.repository.AuthUserRepository;
import com.compadres.shared.exception.AuthenticationException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CustomUserDetailsService implements UserDetailsService {

    private final AuthUserRepository authUserRepository;

    @Override
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        return authUserRepository.findByEmailOrPhone(identifier)
                .orElseThrow(() -> AuthenticationException.userNotFound(identifier));
    }
}
