package com.jstack.csboard.assign;

import java.util.Optional;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.ticket.CsTicket;

/**
 * 메일을 보고 담당자를 고른다. 지금은 {@link LeastLoadedAssigneeRecommender} 하나.
 * AI(LLM) 로 바꿀 때는 이 인터페이스를 구현한 빈을 @Primary 로 추가하면 된다.
 */
public interface AssigneeRecommender {

    Optional<Recommendation> recommend(CsTicket ticket);

    /**
     * @param projectName 추정한 프로젝트 (모르면 null)
     * @param csType      추정한 유형 A/B/C (모르면 null)
     */
    record Recommendation(Member member, String reason, String projectName, String csType) {}
}
