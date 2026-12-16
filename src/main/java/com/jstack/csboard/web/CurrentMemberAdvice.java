package com.jstack.csboard.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.member.MemberService;

import lombok.RequiredArgsConstructor;

/** 화면 컨트롤러에 로그인한 회원(me)을 넣어 준다. */
@ControllerAdvice(assignableTypes = {BoardController.class, TicketController.class})
@RequiredArgsConstructor
public class CurrentMemberAdvice {

    private final MemberService memberService;

    @ModelAttribute("me")
    public Member me(@AuthenticationPrincipal UserDetails user) {
        return user == null ? null : memberService.byEmail(user.getUsername());
    }
}
