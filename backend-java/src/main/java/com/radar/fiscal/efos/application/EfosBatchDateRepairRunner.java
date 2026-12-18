package com.radar.fiscal.efos.application;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@ConditionalOnProperty("radar.efos.repair.batch-id")
public class EfosBatchDateRepairRunner implements ApplicationRunner {
    private final EfosBatchDateRepairService repairService;
    private final ConfigurableApplicationContext context;
    private final @NonNull UUID batchId;

    @Value("${radar.efos.repair.apply:false}")
    private boolean apply;

    public EfosBatchDateRepairRunner(EfosBatchDateRepairService repairService, ConfigurableApplicationContext context,
                                     @Value("${radar.efos.repair.batch-id}") @NonNull UUID batchId) {
        this.repairService = repairService;
        this.context = context;
        this.batchId = batchId;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            EfosBatchDateRepairService.RepairResult result = repairService.repair(batchId, apply);
            System.out.printf("EFOS date repair: mode=%s batchId=%s hash=%s expectedRows=%d dbRows=%d matchedHashes=%d sourceRowsWithDate=%d alreadyCorrect=%d updatesRequired=%d rowsUpdated=%d%n",
                apply ? "APPLY" : "DRY_RUN", result.batchId(), result.verifiedSha256(), result.expectedRows(),
                result.databaseRows(), result.matchedRecordHashes(), result.sourceRowsWithDate(), result.alreadyCorrect(),
                result.updatesRequired(), result.rowsUpdated());
        } finally {
            SpringApplication.exit(context);
        }
    }
}