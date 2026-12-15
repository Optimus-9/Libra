package com.libra.security;

import com.libra.model.User;
import com.libra.repository.UserRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads Libra user credentials from MongoDB by normalized email address.
 */
@Service
public class MongoUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public MongoUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String rawEmail) throws UsernameNotFoundException {
        if (rawEmail == null || rawEmail.isBlank()) {
            throw new UsernameNotFoundException("Invalid credentials.");
        }
        String normalizedEmail = rawEmail.trim().toLowerCase(Locale.ROOT);
        User user = userRepository
                .findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials."));
        return new LibraUserPrincipal(user);
    }
}
