package com.vagcv.garage.batch;

import com.vagcv.garage.audit.SystemIdentity;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobExecutionListener;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * П.9: імпорт працює під власною особою "system:batch-import", а не під користувачем, що натиснув кнопку.
 * Job виконується в окремому потоці (async launcher), де SecurityContext порожній; listener виконується
 * в ТОМУ Ж потоці, що й усі chunk-и, тому created_by/updated_by та REVINFO.username отримають цю особу.
 * Хто саме запустив імпорт - у параметрі job-а requestedBy (BATCH_JOB_EXECUTION_PARAMS), а не в аудиті даних.
 */
@Component
public class ImportIdentityListener implements JobExecutionListener {

    private final ThreadLocal<SecurityContext> previous = new ThreadLocal<>();

    @Override
    public void beforeJob(JobExecution jobExecution) {
        previous.set(SecurityContextHolder.getContext());
        SecurityContextHolder.setContext(SystemIdentity.contextOf(SystemIdentity.BATCH_IMPORT));
    }

    @Override
    public void afterJob(JobExecution jobExecution) {
        SecurityContext before = previous.get();
        previous.remove();
        if (before == null) {
            SecurityContextHolder.clearContext();
        } else {
            SecurityContextHolder.setContext(before);
        }
    }
}
