package com.admitflow.Security.Config;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import com.admitflow.Security.Auth.AuthErrors.DelegatedAuthenticationEntryPoint;
import com.admitflow.Security.Auth.Filter.AuthRateLimitFilter;
import com.admitflow.Security.Auth.Filter.JWTFilter;
import com.admitflow.Security.Auth.Service.UserDetailServiceImpl;
import com.admitflow.Standards.Links;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {
    private JWTFilter jwtfilter;
    private DelegatedAuthenticationEntryPoint authEntryPoint;
    private AuthRateLimitFilter authRateLimitFilter;
    @Autowired
    public SecurityConfig(JWTFilter jwtfilter,DelegatedAuthenticationEntryPoint authEntryPoint, AuthRateLimitFilter authRateLimitFilter) {
        this.jwtfilter = jwtfilter;
        this.authEntryPoint=authEntryPoint;
        this.authRateLimitFilter=authRateLimitFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception  {
        return http
                .formLogin(e -> e.disable())
                .csrf(c -> c.disable())
                .cors(Customizer.withDefaults())
                // .exceptionHandling(e -> e.authenticationEntryPoint(new AccessDeniedException("")))
                .exceptionHandling(e -> e.authenticationEntryPoint(authEntryPoint))
                .sessionManagement(c -> c.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(c -> c
                        .requestMatchers(HttpMethod.OPTIONS, "/**")
                        .permitAll()
                        .requestMatchers(
                                Links.PUBLIC_ENDPOINTS)
                        .permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(authRateLimitFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtfilter,UsernamePasswordAuthenticationFilter.class)
                .build();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider(UserDetailServiceImpl userService, BCryptPasswordEncoder encoder) {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider(userService);
        authProvider.setPasswordEncoder(encoder);
        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) {
        return config.getAuthenticationManager();
    }
}
