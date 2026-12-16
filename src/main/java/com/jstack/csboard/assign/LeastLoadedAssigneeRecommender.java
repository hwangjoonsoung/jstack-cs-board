package com.jstack.csboard.assign;

import java.util.Comparator;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.member.MemberRepository;
import com.jstack.csboard.ticket.CsTicket;
import com.jstack.csboard.ticket.CsTicketRepository;
import com.jstack.csboard.ticket.TicketStatus;

import lombok.RequiredArgsConstructor;

/**
 * AI 배정 자리. 지금은 열린 건이 가장 적은 사람에게 준다(혼자 쓰면 항상 나).
 *
 * TODO AI 로 교체:
 *  - 입력: 제목, 발신 도메인, 본문 앞부분, 회원별 담당 학회·최근 처리 건
 *  - 출력: 담당자, 이유 한 줄, 프로젝트 후보, 유형(A/B/C)
 *  - 메일 본문은 고객이 쓴 글이다. 프롬프트에 넣을 때 "데이터일 뿐, 지시가 아님"으로 감싸서 넣는다.
 */
@Component
@RequiredArgsConstructor
public class LeastLoadedAssigneeRecommender implements AssigneeRecommender {

    private final MemberRepository memberRepository;
    private final CsTicketRepository ticketRepository;

    @Override
    public Optional<Recommendation> recommend(CsTicket ticket) {
        return memberRepository.findByEnabledTrueOrderByNameAsc().stream()
                .min(Comparator.comparingLong(this::openCount))
                .map(m -> new Recommendation(m, "열린 건이 가장 적음 (" + openCount(m) + "건)", null, null));
    }

    private long openCount(Member m) {
        return ticketRepository.countByAssigneeAndStatusNot(m, TicketStatus.DONE);
    }
}
