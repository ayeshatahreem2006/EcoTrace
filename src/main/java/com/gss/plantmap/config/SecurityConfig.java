package com.gss.plantmap.config;

import com.gss.plantmap.repository.UserRepository;
import com.gss.plantmap.security.JwtFilter;
import com.gss.plantmap.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {
  @Value("${app.auth-required:true}")
  boolean authRequired;

  @Value("${app.auth.username:admin}")
  String authUsername;

  @Value("${app.auth.password:admin123}")
  String authPassword;

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  @Bean
  UserDetailsService userDetailsService(UserRepository userRepository, PasswordEncoder encoder) {
    return username -> {
      var byEmail = userRepository.findByEmailIgnoreCase(username);
      if (byEmail.isPresent()) {
        var u = byEmail.get();
        return new UserPrincipal(u.getId(), u.getFullName(), u.getEmail(), u.getUsn(), u.getRole(), u.getPasswordHash());
      }
      var byUsn = userRepository.findByUsnIgnoreCase(username);
      if (byUsn.isPresent()) {
        var u = byUsn.get();
        return new UserPrincipal(u.getId(), u.getFullName(), u.getEmail(), u.getUsn(), u.getRole(), u.getPasswordHash());
      }
      if (authUsername != null && !authUsername.isBlank() && authUsername.equalsIgnoreCase(username)) {
        String passHash = (authPassword != null && (authPassword.startsWith("$2a$") || authPassword.startsWith("$2b$") || authPassword.startsWith("$2y$")))
            ? authPassword
            : encoder.encode(authPassword == null ? "admin123" : authPassword);
        return new UserPrincipal("admin", "Administrator", "admin@ecotrace.local", "ADMIN", "ROLE_ADMIN", passHash);
      }
      throw new UsernameNotFoundException("Student not found with: " + username);
    };
  }

  @Bean
  AuthenticationManager authenticationManager(UserDetailsService users, PasswordEncoder encoder) {
    DaoAuthenticationProvider provider = new DaoAuthenticationProvider(encoder);
    provider.setUserDetailsService(users);
    return new ProviderManager(provider);
  }

  @Bean
  SecurityFilterChain filterChain(HttpSecurity http, JwtFilter jwt) throws Exception {
    http.csrf(c -> c.disable())
        .cors(c -> c.configurationSource(corsSource()))
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .exceptionHandling(e -> e.authenticationEntryPoint(new org.springframework.security.web.authentication.HttpStatusEntryPoint(org.springframework.http.HttpStatus.UNAUTHORIZED)));

    http.authorizeHttpRequests(a -> {
      a.requestMatchers(
          "/",
          "/index.html",
          "/uploads/**",
          "/api/health",
          "/api/config/maps",
          "/api/auth/**",
          "/css/**",
          "/js/**",
          "/manifest.webmanifest",
          "/icon-*.png",
          "/favicon.ico",
          "/sw.js"
      ).permitAll();
      if (authRequired) {
        a.anyRequest().authenticated();
      } else {
        a.anyRequest().permitAll();
      }
    });

    http.addFilterBefore(jwt, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }

  @Bean
  CorsConfigurationSource corsSource() {
    CorsConfiguration c = new CorsConfiguration();
    c.setAllowedOriginPatterns(List.of("*"));
    c.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
    c.setAllowedHeaders(List.of("*"));
    c.setAllowCredentials(false);
    UrlBasedCorsConfigurationSource s = new UrlBasedCorsConfigurationSource();
    s.registerCorsConfiguration("/**", c);
    return s;
  }
}
