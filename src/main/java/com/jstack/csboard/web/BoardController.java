package com.jstack.csboard.web;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestParam;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.member.MemberService;
import com.jstack.csboard.playbook.PlaybookRun;
import com.jstack.csboard.playbook.PlaybookService;
import com.jstack.csboard.playbook.RunQuestion;
import com.jstack.csboard.ticket.CsTicket;
import com.jstack.csboard.ticket.TicketService;
import com.jstack.csboard.ticket.TicketStatus;

import lombok.RequiredArgsConstructor;

/**
 * 보드 한 화면. ?t={id} 가 있으면 그 건의 상세가 오른쪽에서 열린다.
 */
@Controller
@RequiredArgsConstructor
public class BoardController {

    private final TicketService ticketService;
    private final PlaybookService playbookService;
    private final MemberService memberService;

    /** 카드 하나: 건 + 열린 질문 표시 */
    public record Card(CsTicket t, String flag, String flagClass, boolean selected) {
        public boolean hasFlag() {
            return flag != null;
        }
    }

    /** 보드 한 칸 */
    public record Column(String name, String hint, String dot, List<Card> cards) {
        public int getCount() {
            return cards.size();
        }
    }

    @GetMapping("/")
    public String board(@RequestParam(name = "t", required = false) Long selectedId,
                        @ModelAttribute(name = "me", binding = false) Member me, Model model) {
        List<CsTicket> all = ticketService.board();
        Map<Long, RunQuestion> open = playbookService.openQuestionsByTicket(all.stream().map(CsTicket::getId).toList());

        model.addAttribute("columns", List.of(
                column("새 요청", "Gmail", "#1C5FD4", all, open, selectedId, Set.of(TicketStatus.RECEIVED)),
                column("분류", "1~4단계", "#4A5260", all, open, selectedId, Set.of(TicketStatus.CLASSIFYING)),
                column("확인", "B·C만", "#9A4A06", all, open, selectedId, Set.of(TicketStatus.CONFIRMING)),
                column("작업", "5~8단계", "#0F6B5C", all, open, selectedId, Set.of(TicketStatus.WORKING)),
                column("답변", "초안 · 커밋·발송", "#646C79", all, open, selectedId,
                        Set.of(TicketStatus.ANSWERING, TicketStatus.DONE))));

        model.addAttribute("total", all.size());
        model.addAttribute("nNew", all.stream()
                .filter(t -> t.getStatus() == TicketStatus.RECEIVED || t.getStatus() == TicketStatus.CLASSIFYING).count());
        model.addAttribute("nMine", all.stream()
                .filter(t -> t.getAssignee() != null && t.getAssignee().getId().equals(me.getId()))
                .filter(t -> open.containsKey(t.getId()) || t.getStatus() == TicketStatus.ANSWERING)
                .count());
        model.addAttribute("nUrgent", all.stream()
                .filter(t -> t.isUrgent() && t.getStatus() != TicketStatus.DONE).count());
        model.addAttribute("nAnswer", all.stream().filter(t -> t.getStatus() == TicketStatus.ANSWERING).count());

        if (selectedId != null) {
            addDetail(selectedId, model);
        }
        return "board";
    }

    private void addDetail(Long id, Model model) {
        CsTicket t;
        try {
            t = ticketService.get(id);
        } catch (IllegalArgumentException e) {
            return;
        }
        List<PlaybookRun> runs = playbookService.runs(id);
        model.addAttribute("t", t);
        model.addAttribute("runs", runs);
        model.addAttribute("lastRun", runs.isEmpty() ? null : runs.get(0));
        model.addAttribute("question", playbookService.openQuestion(id).orElse(null));
        model.addAttribute("history", ticketService.history(id));
        model.addAttribute("members", memberService.activeMembers());
        model.addAttribute("stepAt", switch (t.getStatus()) {
            case RECEIVED -> 0;
            case CLASSIFYING -> 1;
            case CONFIRMING -> 2;
            case WORKING -> 3;
            case ANSWERING, DONE -> 4;
        });
    }

    private static Column column(String name, String hint, String dot, List<CsTicket> all, Map<Long, RunQuestion> open,
                                 Long selectedId, Set<TicketStatus> statuses) {
        List<Card> cards = all.stream()
                .filter(t -> statuses.contains(t.getStatus()))
                .map(t -> {
                    RunQuestion q = open.get(t.getId());
                    String flag = null;
                    String cls = null;
                    if (q != null && !"confirm".equals(q.getKind())) {
                        flag = q.isHalt() ? "멈춤" : "질문";
                        cls = q.isHalt() ? "tag-urgent" : "tag-warn";
                    }
                    return new Card(t, flag, cls, t.getId().equals(selectedId));
                })
                .toList();
        return new Column(name, hint, dot, cards);
    }
}
