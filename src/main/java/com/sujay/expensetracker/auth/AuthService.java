package com.sujay.expensetracker.auth;

import com.sujay.expensetracker.auth.AuthDtos.AuthResponse;
import com.sujay.expensetracker.auth.AuthDtos.LoginRequest;
import com.sujay.expensetracker.auth.AuthDtos.RegisterRequest;
import com.sujay.expensetracker.common.DuplicateResourceException;
import com.sujay.expensetracker.security.JwtService;
import com.sujay.expensetracker.security.UserPrincipal;
import com.sujay.expensetracker.user.Role;
import com.sujay.expensetracker.user.User;
import com.sujay.expensetracker.user.UserRepository;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateResourceException("Email is already registered");
        }
        User user = userRepository.save(new User(request.name().trim(), email,
                passwordEncoder.encode(request.password()), Role.USER));
        return tokenFor(UserPrincipal.from(user));
    }

    public AuthResponse login(LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password()));
        return tokenFor((UserPrincipal) auth.getPrincipal());
    }

    private AuthResponse tokenFor(UserPrincipal user) {
        return new AuthResponse(jwtService.generateToken(user), "Bearer", jwtService.getExpirationMs(),
                user.id(), user.email());
    }
}
