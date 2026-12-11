package com.ats.chatbot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "app.knowledge.ingestion", name = "enabled", havingValue = "true", matchIfMissing = true)
public class KnowledgeIngestor implements ApplicationRunner {

    private static final String SOURCE = "product-knowledge.pdf";

    private final ObjectProvider<VectorStore> vectorStoreProvider;

    @Override
    public void run(ApplicationArguments args) {
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null) {
            log.warn("Vector store is not configured; skipping knowledge ingestion.");
            return;
        }

        ClassPathResource resource = new ClassPathResource("knowledge/" + SOURCE);
        if (!resource.exists()) {
            log.warn("Knowledge file knowledge/{} not found. Chatbot will answer without documents.", SOURCE);
            return;
        }

        try {
            List<Document> pages = new PagePdfDocumentReader(resource).get();
            List<Document> cleaned = pages.stream()
                    .map(d -> new Document(d.getText().replaceAll("[ \\t]+", " ").replaceAll("\\n{2,}", "\n").trim(),
                            d.getMetadata()))
                    .toList();
            List<Document> chunks = new TokenTextSplitter(250, 80, 5, 10000, true).apply(cleaned);
            String ingestionId = UUID.randomUUID().toString();
            chunks.forEach(chunk -> {
                chunk.getMetadata().put("source", SOURCE);
                chunk.getMetadata().put("ingestionId", ingestionId);
            });

            List<String> previousIds = vectorStore.similaritySearch(
                            SearchRequest.builder()
                                    .query("product mentorship platform")
                                    .topK(10_000)
                                    .similarityThreshold(0)
                                    .filterExpression(new FilterExpressionBuilder().eq("source", SOURCE).build())
                                    .build())
                    .stream()
                    .filter(document -> !ingestionId.equals(document.getMetadata().get("ingestionId")))
                    .map(Document::getId)
                    .toList();
            vectorStore.add(chunks);
            if (!previousIds.isEmpty()) {
                vectorStore.delete(previousIds);
            }
            log.info("Ingested {} chunks from {}", chunks.size(), SOURCE);
        } catch (Exception ex) {
            log.error("Knowledge ingestion failed. Check the Mistral embedding configuration and PostgreSQL connection.", ex);
        }
    }
}