package com.jstack.csboard.config;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** application.yml 의 csboard.* */
@ConfigurationProperties(prefix = "csboard")
public record AppProperties(
        ZoneId zone,
        Api api,
        Admin admin,
        Login login,
        Assign assign,
        Playbook playbook
) {
    public record Api(String token) {}

    public record Admin(String email, String password, String name) {}

    public record Login(int maxFailures, Duration lockDuration) {}

    public record Assign(boolean autoOnIngest) {}

    public record Playbook(List<String> command, String workDir, String reportBaseUrl, String logDir) {
        public boolean hasCommand() {
            return command != null && !command.isEmpty();
        }
    }
}
