package com.jstack.csboard.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.playbook.PlaybookService;
import com.jstack.csboard.ticket.TicketService;

import lombok.RequiredArgsConstructor;

/** 상세 패널의 버튼들. 처리 후 보드로 돌아가 같은 건의 패널을 다시 연다. */
@Controller
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;
    private final PlaybookService playbookService;

    @GetMapping("/tickets/{id}")
    public String detail(@PathVariable Long id) {
        return "redirect:/?t=" + id;
    }

    @PostMapping("/tickets/{id}/ai-assign")
    public String aiAssign(@PathVariable Long id, RedirectAttributes ra) {
        return act(id, ra, "AI가 담당자를 배정했어요", () -> {
            if (!ticketService.aiAssign(id)) throw new IllegalStateException("추천할 담당자가 없어요");
        });
    }

    @PostMapping("/tickets/{id}/assign")
    public String assign(@PathVariable Long id, @RequestParam Long memberId,
                         @ModelAttribute(name = "me", binding = false) Member me, RedirectAttributes ra) {
        return act(id, ra, "담당자를 바꿨어요", () -> ticketService.assign(id, memberId, me));
    }

    @PostMapping("/tickets/{id}/playbook")
    public String startPlaybook(@PathVariable Long id, @ModelAttribute(name = "me", binding = false) Member me,
                                RedirectAttributes ra) {
        return act(id, ra, "플레이북을 시작했어요", () -> playbookService.start(id, me));
    }

    /** 플레이북 질문에 답하기: action = proceed / fix / option */
    @PostMapping("/tickets/{id}/questions/{qid}/answer")
    public String answer(@PathVariable Long id, @PathVariable Long qid,
                         @RequestParam String action,
                         @RequestParam(required = false) Integer option,
                         @RequestParam(required = false) String text,
                         @ModelAttribute(name = "me", binding = false) Member me, RedirectAttributes ra) {
        return act(id, ra, "답을 보냈어요. 플레이북이 이어서 진행해요",
                () -> playbookService.answer(id, qid, action, option, trim(text, 900), me));
    }

    @PostMapping("/tickets/{id}/sent")
    public String sent(@PathVariable Long id, @ModelAttribute(name = "me", binding = false) Member me,
                       RedirectAttributes ra) {
        return act(id, ra, "커밋·발송 끝냄 · 완료로 옮겼어요", () -> ticketService.markSent(id, me));
    }

    @PostMapping("/tickets/{id}/manual-complete")
    public String manualComplete(@PathVariable Long id,
                                 @RequestParam(required = false) String completedByName,
                                 @RequestParam(required = false) String memo,
                                 @ModelAttribute(name = "me", binding = false) Member me, RedirectAttributes ra) {
        return act(id, ra, "수동으로 완료했어요",
                () -> ticketService.completeManually(id, trim(completedByName, 100), trim(memo, 900), me));
    }

    @PostMapping("/tickets/{id}/reopen")
    public String reopen(@PathVariable Long id, @ModelAttribute(name = "me", binding = false) Member me,
                         RedirectAttributes ra) {
        return act(id, ra, "다시 열었어요", () -> ticketService.reopen(id, me));
    }

    @PostMapping("/tickets/{id}/urgent")
    public String urgent(@PathVariable Long id, RedirectAttributes ra) {
        return act(id, ra, "긴급 표시를 바꿨어요", () -> ticketService.toggleUrgent(id));
    }

    @PostMapping("/tickets/{id}/runs/{runId}/cancel")
    public String cancelRun(@PathVariable Long id, @PathVariable Long runId,
                            @ModelAttribute(name = "me", binding = false) Member me, RedirectAttributes ra) {
        return act(id, ra, "실행을 중단 처리했어요", () -> playbookService.cancel(runId, me));
    }

    private String act(Long id, RedirectAttributes ra, String ok, Runnable action) {
        try {
            action.run();
            ra.addFlashAttribute("message", ok);
        } catch (IllegalStateException | IllegalArgumentException e) {
            ra.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/?t=" + id;
    }

    private static String trim(String s, int max) {
        if (s == null) return null;
        s = s.trim();
        return s.length() <= max ? s : s.substring(0, max);
    }
}
