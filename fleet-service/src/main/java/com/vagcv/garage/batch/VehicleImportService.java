package com.vagcv.garage.batch;

import com.vagcv.garage.audit.CurrentAuditor;
import com.vagcv.garage.exception.ConflictException;
import com.vagcv.garage.exception.NotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameter;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.JobParametersInvalidException;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.explore.JobExplorer;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Запуск і моніторинг імпорту.
 *
 * Ідентичність запуску (JobInstance) = job + identifying-параметри: file (ім'я) + fileHash (SHA-256 вмісту).
 * Тож той самий файл (з тим самим вмістом) вдруге Spring Batch не запустить -> 409. Змінений файл -> інший hash -> дозволено.
 * rerun=true додає ідентифікуючий параметр rerunId, і це свідомий новий запуск (інший JobInstance).
 * requestedBy - НЕідентифікуючий параметр: хто натиснув кнопку (в аудиті даних буде system:batch-import).
 */
@Service
public class VehicleImportService {

    private final JobLauncher launcher;
    private final Job job;
    private final JobExplorer explorer;
    private final ImportFileResolver resolver;
    private final CurrentAuditor auditor;

    public VehicleImportService(@Qualifier("importJobLauncher") JobLauncher launcher,
                                @Qualifier("vehicleImportJob") Job job, JobExplorer explorer,
                                ImportFileResolver resolver, CurrentAuditor auditor) {
        this.launcher = launcher;
        this.job = job;
        this.explorer = explorer;
        this.resolver = resolver;
        this.auditor = auditor;
    }

    public ImportLaunchResponse launch(String fileName, boolean rerun) {
        Path file = resolver.resolve(fileName);                 // 400 / 404 ще ДО будь-якого запуску
        JobParametersBuilder params = new JobParametersBuilder()
                .addString("file", file.getFileName().toString(), true)
                .addString("fileHash", sha256(file), true)
                .addString("requestedBy", auditor.current().orElse("unknown"), false);
        if (rerun) {
            params.addString("rerunId", UUID.randomUUID().toString(), true);
        }
        try {
            JobExecution execution = launcher.run(job, params.toJobParameters());
            return new ImportLaunchResponse(execution.getId(), execution.getJobInstance().getInstanceId(),
                    file.getFileName().toString(), execution.getStatus().name(),
                    "/api/admin/imports/" + execution.getId());
        } catch (JobInstanceAlreadyCompleteException e) {
            throw new ConflictException("File '" + file.getFileName() + "' with this content was already imported. "
                    + "Use rerun=true to run it again deliberately.");
        } catch (JobExecutionAlreadyRunningException e) {
            throw new ConflictException("Import of '" + file.getFileName() + "' is already running");
        } catch (JobRestartException e) {
            throw new ConflictException("Import of '" + file.getFileName() + "' cannot be restarted: " + e.getMessage());
        } catch (JobParametersInvalidException e) {
            throw new InvalidImportFileException("Invalid import parameters: " + e.getMessage());
        }
    }

    public ImportStatusDto status(long executionId) {
        JobExecution execution = explorer.getJobExecution(executionId);
        if (execution == null || !ImportJobConfig.JOB_NAME.equals(execution.getJobInstance().getJobName())) {
            throw new NotFoundException("Import execution " + executionId + " not found");
        }
        Map<String, String> parameters = new LinkedHashMap<>();
        JobParameters jobParameters = execution.getJobParameters();
        for (Map.Entry<String, JobParameter<?>> p : jobParameters.getParameters().entrySet()) {
            parameters.put(p.getKey(), String.valueOf(p.getValue().getValue()));
        }
        List<ImportStatusDto.StepDto> steps = execution.getStepExecutions().stream().map(this::toDto).toList();
        return new ImportStatusDto(execution.getId(), execution.getStatus().name(),
                execution.getExitStatus().getExitCode(), truncate(execution.getExitStatus().getExitDescription()),
                execution.getStartTime(), execution.getEndTime(), parameters, steps);
    }

    private ImportStatusDto.StepDto toDto(StepExecution s) {
        return new ImportStatusDto.StepDto(s.getStepName(), s.getStatus().name(), s.getReadCount(), s.getWriteCount(),
                s.getFilterCount(), s.getSkipCount(), s.getReadSkipCount(), s.getProcessSkipCount(), s.getWriteSkipCount(),
                s.getCommitCount(), s.getRollbackCount());
    }

    private static String truncate(String text) {
        if (text == null || text.length() <= 500) {
            return text;
        }
        return text.substring(0, 500) + "...";
    }

    static String sha256(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int n;
            while ((n = in.read(buffer)) > 0) {
                digest.update(buffer, 0, n);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot hash import file", e);
        }
    }
}
