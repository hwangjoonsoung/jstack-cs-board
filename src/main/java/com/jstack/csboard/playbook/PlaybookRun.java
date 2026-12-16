package com.jstack.csboard.playbook;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.jstack.csboard.member.Member;
import com.jstack.csboard.ticket.CsTicket;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 플레이북 실행 1회. 끝나면 jstack 실행 기록(4절 JSON)이 여기에 채워진다. */
@Entity
@Table(name = "playbook_runs")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaybookRun {

    public enum Status {
        RUNNING("실행 중"), SUCCEEDED("끝까지 감"), FAILED("중단");

        private final String label;

        Status(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_id")
    private CsTicket ticket;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "started_by_id")
    private Member startedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status = Status.RUNNING;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "finished_at")
    private LocalDateTime finishedAt;

    // ---- jstack 실행 기록 ----
    @Column(name = "run_key") private String runKey;
    private String env;
    private String project;
    @Column(name = "request_summary") private String requestSummary;
    private String playbook;
    private String pick;
    @Column(name = "playbook_changed") private Boolean playbookChanged;
    private Integer loops;
    @Column(name = "files_changed") private Integer filesChanged;
    private String verdict;
    private String cause;
    private String note;
    @Column(name = "gates_json", columnDefinition = "json") private String gatesJson;
    @Column(name = "violations_json", columnDefinition = "json") private String violationsJson;

    // ---- cs 플레이북 결과물 ----
    @Column(name = "mail_draft", columnDefinition = "TEXT") private String mailDraft;
    @Column(name = "commit_log") private String commitLog;
    @Column(name = "svn_status", columnDefinition = "TEXT") private String svnStatus;

    @Column(name = "failure_reason") private String failureReason;
    @Column(name = "raw_report", columnDefinition = "json") private String rawReport;

    @OneToMany(mappedBy = "run", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("seq asc")
    private List<PlaybookRunStep> steps = new ArrayList<>();

    public PlaybookRun(CsTicket ticket, Member startedBy, LocalDateTime now) {
        this.ticket = ticket;
        this.startedBy = startedBy;
        this.startedAt = now;
    }

    public boolean isRunning() {
        return status == Status.RUNNING;
    }

    public void applyReport(RunReport r, String rawJson, LocalDateTime now) {
        runKey = cut(r.runId(), 40);
        env = cut(r.env(), 20);
        project = cut(r.project(), 200);
        requestSummary = cut(r.request(), 500);
        playbook = cut(r.playbook(), 40);
        pick = cut(r.pick(), 20);
        playbookChanged = r.playbookChanged();
        loops = r.loops();
        filesChanged = r.filesChanged();
        verdict = cut(r.verdict(), 10);
        cause = cut(r.cause(), 100);
        note = cut(r.note(), 1000);
        gatesJson = r.gates() == null ? null : r.gates().toString();
        violationsJson = r.violations() == null ? null : r.violations().toString();
        mailDraft = r.mailDraft();
        commitLog = cut(r.commitLog(), 500);
        svnStatus = r.svnStatus();
        rawReport = rawJson;

        steps.clear();
        if (r.steps() != null) {
            int seq = 0;
            for (RunReport.Step s : r.steps()) {
                steps.add(new PlaybookRunStep(this, seq++, s));
            }
        }
        status = r.reachedEnd() ? Status.SUCCEEDED : Status.FAILED;
        if (!r.reachedEnd()) failureReason = "플레이북이 끝까지 가지 않음 (outcome=" + r.outcome() + ")";
        finishedAt = now;
    }

    public void fail(String reason, LocalDateTime now) {
        status = Status.FAILED;
        failureReason = cut(reason, 500);
        finishedAt = now;
    }

    static String cut(String s, int max) {
        return (s == null || s.length() <= max) ? s : s.substring(0, max);
    }
}
