package com.vagcv.garage.batch;

import com.vagcv.garage.domain.Vehicle;
import com.vagcv.garage.repository.VehicleRepository;
import jakarta.persistence.EntityManagerFactory;
import jakarta.validation.Validator;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.launch.support.TaskExecutorJobLauncher;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.item.database.JpaItemWriter;
import org.springframework.batch.item.database.builder.JpaItemWriterBuilder;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.FlatFileParseException;
import org.springframework.batch.item.file.builder.FlatFileItemReaderBuilder;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * ЛР 11: chunk-oriented job імпорту авто з CSV.
 *
 *   FlatFileItemReader  --(VehicleCsvRow)-->  VehicleImportProcessor  --(Vehicle | null)-->  JpaItemWriter
 *   читає по одному       валідація, create/update/filter              пише chunk однією транзакцією
 *
 * Один chunk = одна транзакція: прочитали chunkSize рядків, обробили, записали, commit. Якщо в chunk-у є "поганий"
 * рядок, крок відкочує chunk і проходить його ПО ОДНОМУ елементу, пропускаючи лише поганий (skip + scan).
 */
@Configuration
@EnableConfigurationProperties(ImportProperties.class)
public class ImportJobConfig {

    public static final String JOB_NAME = "vehicleImportJob";
    public static final String STEP_NAME = "importVehiclesStep";

    /**
     * Окремий launcher з асинхронним виконанням: run() повертається одразу (ідентифікатор execution),
     * а job працює у власному потоці - звідси відповідь 202 Accepted. Не реєструємо executor як bean,
     * щоб не вимкнути стандартний applicationTaskExecutor Spring Boot.
     */
    @Bean(name = "importJobLauncher")
    JobLauncher importJobLauncher(JobRepository jobRepository) throws Exception {
        TaskExecutorJobLauncher launcher = new TaskExecutorJobLauncher();
        launcher.setJobRepository(jobRepository);
        launcher.setTaskExecutor(new SimpleAsyncTaskExecutor("vehicle-import-"));
        launcher.afterPropertiesSet();
        return launcher;
    }

    @Bean
    Job vehicleImportJob(JobRepository jobRepository, @Qualifier(STEP_NAME) Step importVehiclesStep,
                         ImportIdentityListener identityListener) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .listener(identityListener)
                .start(importVehiclesStep)
                .build();
    }

    @Bean(name = STEP_NAME)
    Step importVehiclesStep(JobRepository jobRepository, PlatformTransactionManager transactionManager,
                            FlatFileItemReader<VehicleCsvRow> vehicleCsvReader, VehicleImportProcessor vehicleImportProcessor,
                            JpaItemWriter<Vehicle> vehicleWriter, ImportSkipListener skipListener, ImportProperties props) {
        return new StepBuilder(STEP_NAME, jobRepository)
                .<VehicleCsvRow, Vehicle>chunk(props.chunkSize(), transactionManager)   // розмір chunk - з конфігурації
                .reader(vehicleCsvReader)
                .processor(vehicleImportProcessor)
                .writer(vehicleWriter)
                .faultTolerant()
                .skip(FlatFileParseException.class)          // зламаний рядок CSV
                .skip(InvalidVehicleRowException.class)      // рядок не пройшов правила
                .skipLimit(props.skipLimit())                // більше ліміту - крок FAILED
                .listener(skipListener)
                .build();
    }

    /** @StepScope: bean створюється на кожен запуск і бачить jobParameters (ім'я файлу). */
    @Bean
    @StepScope
    FlatFileItemReader<VehicleCsvRow> vehicleCsvReader(@Value("#{jobParameters['file']}") String file,
                                                      ImportFileResolver resolver) {
        return new FlatFileItemReaderBuilder<VehicleCsvRow>()
                .name("vehicleCsvReader")                                  // ключ стану в ExecutionContext (рестарт з місця збою)
                .resource(new FileSystemResource(resolver.resolve(file)))  // повторна перевірка шляху: захист у глибину
                .encoding("UTF-8")
                .linesToSkip(1)                                            // заголовок
                .lineMapper(new VehicleCsvLineMapper())
                .build();
    }

    @Bean
    @StepScope
    VehicleImportProcessor vehicleImportProcessor(VehicleRepository vehicles, Validator validator) {
        return new VehicleImportProcessor(vehicles, validator);
    }

    @Bean
    JpaItemWriter<Vehicle> vehicleWriter(EntityManagerFactory emf) {
        return new JpaItemWriterBuilder<Vehicle>().entityManagerFactory(emf).build();
    }
}
