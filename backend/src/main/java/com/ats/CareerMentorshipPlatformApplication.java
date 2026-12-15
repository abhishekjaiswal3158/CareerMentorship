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
@SpringBootApplication
public class CareerMentorshipPlatformApplication {

    public static void main(String[] args) {
        // Avoid sending legacy host timezone aliases unsupported by PostgreSQL 18.
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
        ConfigurableApplicationContext context =
                SpringApplication.run(CareerMentorshipPlatformApplication.class, args);
        String[] beans = context.getBeanNamesForType(VectorStore.class);
        String[] embeddingModels = context.getBeanNamesForType(EmbeddingModel.class);

        System.out.println("EmbeddingModel beans: " + Arrays.toString(embeddingModels));
        System.out.println("VectorStore beans: " + Arrays.toString(beans));
    }
}