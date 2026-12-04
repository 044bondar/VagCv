package com.vagcv.garage.reporting;

import freemarker.core.TemplateClassResolver;
import freemarker.template.TemplateExceptionHandler;
import java.util.Locale;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@org.springframework.context.annotation.Configuration
@EnableConfigurationProperties(ReportingProperties.class)
public class ReportingConfig {

    /**
     * Свій FreeMarker (без spring-boot-starter-freemarker, щоб не втручатися у Thymeleaf-інтерфейс).
     * Шаблони .ftlh = автоматичне HTML-екранування: значення з БД (марка, модель) не можуть зламати розмітку.
     * RETHROW: помилка шаблону не друкується в документ, а кидається.
     */
    @Bean
    freemarker.template.Configuration reportingFreeMarker() {
        freemarker.template.Configuration cfg = new freemarker.template.Configuration(
                freemarker.template.Configuration.VERSION_2_3_33);
        cfg.setClassLoaderForTemplateLoading(ReportingConfig.class.getClassLoader(), "reporting");
        cfg.setDefaultEncoding("UTF-8");
        cfg.setLocale(Locale.forLanguageTag("uk"));
        cfg.setNumberFormat("computer");   // числа в шаблон потрапляють без локальних розділювачів; форматування - у Java
        cfg.setTemplateExceptionHandler(TemplateExceptionHandler.RETHROW_HANDLER);
        cfg.setLogTemplateExceptions(false);
        cfg.setWrapUncheckedExceptions(true);
        cfg.setFallbackOnNullLoopVariable(false);
        cfg.setNewBuiltinClassResolver(TemplateClassResolver.ALLOWS_NOTHING_RESOLVER);   // шаблон не може створювати Java-об'єкти
        return cfg;
    }
}
