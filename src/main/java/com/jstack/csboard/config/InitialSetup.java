package com.jstack.csboard.config;

import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.member.MemberRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Configuration
@Order(1)
@RequiredArgsConstructor
public class InitialSetup implements ApplicationRunner {

    private final AppProperties props;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;

    @Bean
    static Clock clock(AppProperties props) {
        return Clock.system(props.zone());
    }

    /** 회원이 아무도 없을 때만 csboard.admin.* 로 첫 관리자를 만든다. */
    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (memberRepository.count() > 0) {
            return;
        }
        var admin = props.admin();
        if (admin.email() == null || admin.email().isBlank() || admin.password() == null || admin.password().isBlank()) {
            log.warn("회원이 없습니다. CSBOARD_ADMIN_EMAIL / CSBOARD_ADMIN_PASSWORD 를 설정하고 다시 시작하세요.");
            return;
        }
        memberRepository.save(new Member(admin.email(), passwordEncoder.encode(admin.password()),
                admin.name(), Member.Role.ADMIN, LocalDateTime.now(Clock.system(props.zone()))));
        log.info("첫 관리자 계정을 만들었습니다: {}", admin.email());
    }
}
