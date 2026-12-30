package com.ats;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableAsync;

import java.util.Arrays;
import java.util.TimeZone;

@EnableAsync
@org.springframework.scheduling.annotation.EnableScheduling
@SpringBootApplication
public class CareerMentorshipPlatformApplication {

    public static void main(String[] args) {
        // Set by name, because PostgreSQL 18 rejects old host aliases. Follow-ups and sessions use this local time.
        TimeZone.setDefault(TimeZone.getTimeZone(System.getenv().getOrDefault("APP_TIME_ZONE", "Asia/Kolkata")));
        ConfigurableApplicationContext context =
                SpringApplication.run(CareerMentorshipPlatformApplication.class, args);
        String[] beans = context.getBeanNamesForType(VectorStore.class);
        String[] embeddingModels = context.getBeanNamesForType(EmbeddingModel.class);

        System.out.println("EmbeddingModel beans: " + Arrays.toString(embeddingModels));
        System.out.println("VectorStore beans: " + Arrays.toString(beans));
    }
}