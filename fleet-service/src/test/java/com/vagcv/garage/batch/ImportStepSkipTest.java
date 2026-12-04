package com.vagcv.garage.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.repository.VehicleRepository;
import jakarta.validation.Validation;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.repository.support.ResourcelessJobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.batch.support.transaction.ResourcelessTransactionManager;
import org.springframework.core.io.FileSystemResource;

/**
 * П.6, 8: реальний chunk-крок (reader -> processor -> writer) з тими самими компонентами, що й у проді,
 * але без БД: репозиторій job-ів "resourceless", writer збирає записане в список.
 * Перевіряємо: лічильники, skip до ліміту, FAILED понад ліміт, рядок і причина в логу.
 */
class ImportStepSkipTest {

    @TempDir
    Path dir;

    private final VehicleRepository vehicles = mock(VehicleRepository.class);
    private final List<Vehicle> written = new ArrayList<>();
    private ListAppender<ILoggingEvent> logs;
    private Logger importLogger;

    @BeforeEach
    void setUp() {
        when(vehicles.findByVin("WVWZZZ1KZAW200001")).thenReturn(Optional.of(existing("WVWZZZ1KZAW200001", "6500.00", 210000)));
        when(vehicles.findByVin("WVWZZZ3CZ9E200002")).thenReturn(Optional.of(existing("WVWZZZ3CZ9E200002", "5400.00", 265000)));
        importLogger = (Logger) LoggerFactory.getLogger("com.vagcv.garage.batch.IMPORT");
        logs = new ListAppender<>();
        logs.start();
        importLogger.addAppender(logs);
    }

    @AfterEach
    void tearDown() {
        importLogger.detachAppender(logs);
    }

    private static Vehicle existing(String vin, String target, int mileage) {
        Vehicle v = new Vehicle();
        v.setVin(vin);
        v.setBrand("Volkswagen");
        v.setModel(vin.endsWith("1") ? "Golf" : "Passat");
        v.setManufactureYear(vin.endsWith("1") ? 2011 : 2009);
        v.setMileageKm(mileage);
        v.setPurchasePrice(new BigDecimal(vin.endsWith("1") ? "4800.00" : "3900.00"));
        v.setTargetResalePrice(new BigDecimal(target));
        return v;
    }

    private JobExecution run(String csv, int chunkSize, int skipLimit) throws Exception {
        Path file = dir.resolve("in.csv");
        Files.writeString(file, csv);
        JobRepository repository = new ResourcelessJobRepository();
        ResourcelessTransactionManager tx = new ResourcelessTransactionManager();

        FlatFileItemReader<VehicleCsvRow> reader = new FlatFileItemReaderBuilder<VehicleCsvRow>()
                .name("testReader").resource(new FileSystemResource(file)).linesToSkip(1)
                .lineMapper(new VehicleCsvLineMapper()).build();
        var processor = new VehicleImportProcessor(vehicles, Validation.buildDefaultValidatorFactory().getValidator());

        var step = new StepBuilder("importVehiclesStep", repository)
                .<VehicleCsvRow, Vehicle>chunk(chunkSize, tx)
                .reader(reader).processor(processor).writer(chunk -> written.addAll(chunk.getItems()))
                .faultTolerant()
                .skip(FlatFileParseException.class).skip(InvalidVehicleRowException.class).skipLimit(skipLimit)
                .listener(new ImportSkipListener())
                .build();
        Job job = new JobBuilder("vehicleImportJob", repository).start(step).build();

        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(repository);
        launcher.afterPropertiesSet();
        return launcher.run(job, new JobParametersBuilder().addString("file", "in.csv").toJobParameters());
    }

    private static final String HEADER = "vin,brand,model,manufactureYear,mileageKm,purchasePrice,targetResalePrice\n";

    private static final String MIXED = HEADER
            + "WVWZZZ1KZAW200001,Volkswagen,Golf,2011,210000,4800.00,6500.00\n"      // 2: без змін -> filter
            + "WVWZZZ3CZ9E200002,Volkswagen,Passat,2009,271500,3900.00,5400.00\n"    // 3: інший пробіг -> update
            + "SHORTVIN,Audi,A3,2013,150000,5000.00,7000.00\n"                       // 4: погане правило -> skip (process)
            + "WBAXXXXXXXX200008,BMW,320d,abc,120000,9000.00,11500.00\n"             // 5: не число -> skip (read)
            + "WBA3A5C50DF200009,BMW,320d,2013,120000\n"                             // 6: бракує колонок -> skip (read)
            + "WDD2050421R200010,Mercedes-Benz,C220,2014,133000,10200.00,13400.00\n"; // 7: нове -> create

    @Test
    void badRowsAreSkippedWithinLimit_andCountersAddUp() throws Exception {
        JobExecution execution = run(MIXED, 2, 3);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        StepExecution step = execution.getStepExecutions().iterator().next();
        assertThat(step.getReadCount()).isEqualTo(4);          // успішно прочитані: 2, 3, 4, 7
        assertThat(step.getReadSkipCount()).isEqualTo(2);      // рядки 5 і 6
        assertThat(step.getProcessSkipCount()).isEqualTo(1);   // рядок 4
        assertThat(step.getSkipCount()).isEqualTo(3);
        assertThat(step.getFilterCount()).isEqualTo(1);        // рядок 2
        assertThat(step.getWriteCount()).isEqualTo(2);         // рядки 3 і 7
        assertThat(written).extracting(Vehicle::getVin)
                .containsExactlyInAnyOrder("WVWZZZ3CZ9E200002", "WDD2050421R200010");
    }

    @Test
    void everySkipIsLoggedWithRowNumberAndReason() throws Exception {
        run(MIXED, 2, 3);

        List<String> lines = logs.list.stream().map(ILoggingEvent::getFormattedMessage).toList();
        assertThat(lines).hasSize(3);
        assertThat(lines).anyMatch(l -> l.contains("row=4") && l.contains("stage=process") && l.contains("VIN must be exactly 17"));
        assertThat(lines).anyMatch(l -> l.contains("row=5") && l.contains("stage=read") && l.contains("malformed row"));
        assertThat(lines).anyMatch(l -> l.contains("row=6") && l.contains("stage=read"));
    }

    @Test
    void moreBadRowsThanSkipLimit_failsTheStep() throws Exception {
        String csv = HEADER + "B1,A,A,2013,1,1.00,2.00\nB2,A,A,2013,1,1.00,2.00\nB3,A,A,2013,1,1.00,2.00\nB4,A,A,2013,1,1.00,2.00\n";

        JobExecution execution = run(csv, 2, 2);

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.FAILED);
        assertThat(execution.getAllFailureExceptions()).anyMatch(ImportStepSkipTest::causedBySkipLimit);
        assertThat(written).isEmpty();
    }

    private static boolean causedBySkipLimit(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof org.springframework.batch.core.step.skip.SkipLimitExceededException) {
                return true;
            }
        }
        return false;
    }

    @Test
    void sameJobParametersAreTheSameJobInstanceIdentity() {
        JobParameters a = new JobParametersBuilder().addString("file", "x.csv").addString("fileHash", "h1").toJobParameters();
        JobParameters b = new JobParametersBuilder().addString("file", "x.csv").addString("fileHash", "h1").toJobParameters();
        JobParameters rerun = new JobParametersBuilder().addString("file", "x.csv").addString("fileHash", "h1")
                .addString("rerunId", "1").toJobParameters();

        assertThat(a).isEqualTo(b);
        assertThat(a).isNotEqualTo(rerun);
    }
}
