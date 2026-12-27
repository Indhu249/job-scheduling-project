package com.jobscheduler.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class WebhookTriggerJob implements JobHandler {

    public static final String TYPE = "WEBHOOK_TRIGGER";
    private static final Logger log = LoggerFactory.getLogger(WebhookTriggerJob.class);

    @Override
    public String getJobType() {
        return TYPE;
    }

    @Override
    public String getDescription() {
        return "Simulates outbound HTTP webhook callbacks with custom method and JSON payload.";
    }

    @Override
    public String execute(JobContext context) throws Exception {
        JsonNode payload = context.payloadAsJson();
        String url = payload.path("url").asText("");
        String method = payload.path("method").asText("POST").toUpperCase();

        if (url.isBlank() || (!url.startsWith("http://") && !url.startsWith("https://"))) {
            throw new IllegalArgumentException("WEBHOOK_TRIGGER payload requires valid http(s) 'url'");
        }

        long delayMs = payload.path("delayMs").asLong(0);
        if (delayMs > 0) {
            Thread.sleep(Math.min(delayMs, 30_000));
        }

        if (payload.path("simulateFailure").asBoolean(false)) {
            throw new RuntimeException("Simulated webhook HTTP 503 Service Unavailable for " + url);
        }

        int failUntilAttempt = payload.path("failUntilAttempt").asInt(0);
        if (failUntilAttempt > 0 && context.getAttemptCount() <= failUntilAttempt) {
            throw new RuntimeException("Simulated webhook timeout on attempt " + context.getAttemptCount());
        }

        log.info("[WEBHOOK_TRIGGER] jobId={} attempt={} method={} url={}",
                context.getJobId(), context.getAttemptCount(), method, url);

        return String.format("{\"url\":\"%s\",\"method\":\"%s\",\"httpStatus\":200,\"attempt\":%d}",
                url.replace("\"", "\\\""), method, context.getAttemptCount());
    }
}
