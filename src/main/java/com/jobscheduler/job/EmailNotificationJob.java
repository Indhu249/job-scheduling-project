package com.jobscheduler.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class EmailNotificationJob implements JobHandler {

    public static final String TYPE = "EMAIL_NOTIFICATION";
    private static final Logger log = LoggerFactory.getLogger(EmailNotificationJob.class);

    @Override
    public String getJobType() {
        return TYPE;
    }

    @Override
    public String getDescription() {
        return "Sends mock email notifications to recipients specified in the JSON payload.";
    }

    @Override
    public String execute(JobContext context) throws Exception {
        JsonNode payload = context.payloadAsJson();
        String to = payload.path("to").asText("");
        String subject = payload.path("subject").asText("(no subject)");
        String body = payload.path("body").asText("");

        if (to.isBlank()) {
            throw new IllegalArgumentException("EMAIL_NOTIFICATION payload requires non-empty 'to' field");
        }

        simulateOptionalDelay(payload);
        simulateOptionalFailure(payload, context.getAttemptCount());

        log.info("[EMAIL_NOTIFICATION] jobId={} attempt={} to={} subject='{}' bodyLength={}",
                context.getJobId(), context.getAttemptCount(), to, subject, body.length());

        return String.format("{\"delivered\":true,\"to\":\"%s\",\"subject\":\"%s\",\"attempt\":%d}",
                escapeJson(to), escapeJson(subject), context.getAttemptCount());
    }

    private void simulateOptionalDelay(JsonNode payload) throws InterruptedException {
        long delayMs = payload.path("delayMs").asLong(0);
        if (delayMs > 0) {
            Thread.sleep(Math.min(delayMs, 30_000));
        }
    }

    private void simulateOptionalFailure(JsonNode payload, int attempt) {
        if (payload.path("simulateFailure").asBoolean(false)) {
            throw new RuntimeException("Simulated SMTP delivery failure on attempt " + attempt);
        }
        int failUntilAttempt = payload.path("failUntilAttempt").asInt(0);
        if (failUntilAttempt > 0 && attempt <= failUntilAttempt) {
            throw new RuntimeException(
                    "Simulated transient SMTP error on attempt " + attempt + " (succeeds after attempt " + failUntilAttempt + ")");
        }
    }

    private String escapeJson(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
