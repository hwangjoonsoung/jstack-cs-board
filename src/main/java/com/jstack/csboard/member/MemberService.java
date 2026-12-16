package com.jstack.csboard.member;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.jstack.csboard.config.AppProperties;

import lombok.RequiredArgsConstructor;

/** 로그인용 UserDetailsService 겸 회원 조회. 로그인 아이디는 이메일. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MemberService implements UserDetailsService {

    private final MemberRepository memberRepository;
    private final AppProperties props;
    private final Clock clock;

    @Override
    public UserDetails loadUserByUsername(String email) {
        Member m = memberRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("no member"));
        return User.withUsername(m.getEmail())
                .password(m.getPasswordHash())
                .roles(m.getRole().name())
                .disabled(!m.isEnabled())
                .accountLocked(m.isLocked(now()))
                .build();
    }

    public Member byEmail(String email) {
        return memberRepository.findByEmail(email)
                .orElseThrow(() -> new IllegalStateException("로그인한 회원을 찾을 수 없어요"));
    }

    public List<Member> activeMembers() {
        return memberRepository.findByEnabledTrueOrderByNameAsc();
    }

    @Transactional
    public void recordFailure(String email) {
        memberRepository.findByEmail(email).ifPresent(m ->
                m.loginFailed(props.login().maxFailures(), props.login().lockDuration(), now()));
    }

    @Transactional
    public void recordSuccess(String email) {
        memberRepository.findByEmail(email).ifPresent(Member::loginSucceeded);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
