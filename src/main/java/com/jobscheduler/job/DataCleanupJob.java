package com.jobscheduler.job;

import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class DataCleanupJob implements JobHandler {

    public static final String TYPE = "DATA_CLEANUP";
    private static final Logger log = LoggerFactory.getLogger(DataCleanupJob.class);

    @Override
    public String getJobType() {
        return TYPE;
    }

    @Override
    public String getDescription() {
        return "Simulates batched cleanup of expired records from target tables based on retention policy.";
    }

    @Override
    public String execute(JobContext context) throws Exception {
        JsonNode payload = context.payloadAsJson();
        String targetTable = payload.path("targetTable").asText("temp_sessions");
        int retentionDays = payload.path("retentionDays").asInt(30);
        int batchSize = payload.path("batchSize").asInt(500);

        if (retentionDays < 0) {
            throw new IllegalArgumentException("DATA_CLEANUP payload 'retentionDays' must be >= 0");
        }

        long delayMs = payload.path("delayMs").asLong(0);
        if (delayMs > 0) {
            Thread.sleep(Math.min(delayMs, 30_000));
        }

        if (payload.path("simulateFailure").asBoolean(false)) {
            throw new RuntimeException("Simulated database lock timeout during cleanup of " + targetTable);
        }

        int simulatedDeleted = Math.max(0, Math.min(batchSize, payload.path("simulatedRecords").asInt(42)));
        log.info("[DATA_CLEANUP] jobId={} attempt={} table={} retentionDays={} deletedRecords={}",
                context.getJobId(), context.getAttemptCount(), targetTable, retentionDays, simulatedDeleted);

        return String.format("{\"targetTable\":\"%s\",\"retentionDays\":%d,\"deletedRecords\":%d,\"attempt\":%d}",
                targetTable.replace("\"", "\\\""), retentionDays, simulatedDeleted, context.getAttemptCount());
    }
}
