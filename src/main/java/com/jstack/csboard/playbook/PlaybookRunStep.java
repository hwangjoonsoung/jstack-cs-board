package com.jstack.csboard.playbook;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 실행 기록 steps[] 한 줄 */
@Entity
@Table(name = "playbook_run_steps")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaybookRunStep {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "run_id")
    private PlaybookRun run;

    private int seq;

    @Column(name = "step_no")
    private String stepNo;

    private String name;

    /** done / skipped_optional / skipped / not_reached */
    private String status;

    private String role;

    private String part;

    private String substitute;

    PlaybookRunStep(PlaybookRun run, int seq, RunReport.Step s) {
        this.run = run;
        this.seq = seq;
        this.stepNo = PlaybookRun.cut(s.no(), 10);
        this.name = PlaybookRun.cut(s.name(), 100);
        this.status = PlaybookRun.cut(s.status(), 30);
        this.role = PlaybookRun.cut(s.role(), 50);
        this.part = PlaybookRun.cut(s.part(), 200);
        this.substitute = (s.substitute() == null || s.substitute().isNull()) ? null
                : PlaybookRun.cut(s.substitute().isTextual() ? s.substitute().asText() : s.substitute().toString(), 500);
    }

    public String getStatusLabel() {
        if (status == null) return "";
        return switch (status) {
            case "done" -> "완료";
            case "skipped_optional" -> "선택 생략";
            case "skipped" -> "생략(문제)";
            case "not_reached" -> "못 감";
            default -> status;
        };
    }
}
