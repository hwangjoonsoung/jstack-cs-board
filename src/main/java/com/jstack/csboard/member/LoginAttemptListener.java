package com.jstack.csboard.member;

import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;

/** 로그인 실패 횟수를 세고, 성공하면 초기화한다. */
@Component
@RequiredArgsConstructor
public class LoginAttemptListener {

    private final MemberService memberService;

    @EventListener
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        memberService.recordFailure(event.getAuthentication().getName());
    }

    @EventListener
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication() instanceof UsernamePasswordAuthenticationToken) {
            memberService.recordSuccess(event.getAuthentication().getName());
        }
    }
}
