package com.flowdesk.backend.security;

import com.flowdesk.backend.repository.UserRepository;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Rebuilds the principal from the database on each request so that role changes
 * and disabled accounts take effect without waiting for the token to expire.
 */
@Component
public class UserAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final UserRepository userRepository;

    public UserAuthenticationConverter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        long userId;
        try {
            userId = Long.parseLong(jwt.getSubject());
        } catch (NumberFormatException e) {
            throw new InvalidBearerTokenException("Invalid token subject");
        }
        var user = userRepository.findWithRolesById(userId)
                .orElseThrow(() -> new InvalidBearerTokenException("Unknown user"));
        if (!user.isEnabled()) {
            throw new DisabledException("Account is disabled");
        }
        AuthUser principal = AuthUser.from(user);
        return new UsernamePasswordAuthenticationToken(principal, jwt, principal.authorities());
    }
}
