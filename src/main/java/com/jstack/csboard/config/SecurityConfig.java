package com.jstack.csboard.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import com.jstack.csboard.member.LoginFailureHandler;

/**
 * 화면은 세션 로그인(폼), /api/** 는 세션 없이 API 키로만.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /** 메일 수집기·플레이북이 부르는 API. 헤더 X-Api-Token 이 맞아야 통과. */
    @Bean
    @Order(1)
    SecurityFilterChain apiChain(HttpSecurity http, AppProperties props) throws Exception {
        http.securityMatcher("/api/**")
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new ApiTokenFilter(props.api().token()), UsernamePasswordAuthenticationFilter.class)
                .authorizeHttpRequests(a -> a.anyRequest().hasRole("API"));
        return http.build();
    }

    /** 사람이 쓰는 화면. 세션 로그인 + CSRF. */
    @Bean
    @Order(2)
    SecurityFilterChain webChain(HttpSecurity http, LoginFailureHandler failureHandler) throws Exception {
        http.authorizeHttpRequests(a -> a
                        .requestMatchers("/login", "/css/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .formLogin(f -> f
                        .loginPage("/login")
                        .usernameParameter("email")
                        .defaultSuccessUrl("/", true)
                        .failureHandler(failureHandler)
                        .permitAll())
                .logout(l -> l
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .deleteCookies("JSESSIONID"))
                .sessionManagement(s -> s
                        .sessionFixation(f -> f.migrateSession())
                        .maximumSessions(1)               // 같은 계정 동시 로그인 1개
                        .expiredUrl("/login?expired"));
        // TODO 2단계 인증(TOTP): 로그인 성공 후 /login/otp 로 보내고, 코드 확인 전까지 권한을 주지 않는다.
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /** maximumSessions 가 세션 종료를 알 수 있게 */
    @Bean
    HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }
}
