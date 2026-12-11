package com.ats.chatbot.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class RagKnowledgeService {

    private static final double MIN_SIMILARITY = 0.35;

    private final ObjectProvider<VectorStore> vectorStoreProvider;

    /**
     * Returns the text of the most relevant knowledge chunks for a question.
     * An empty list means nothing relevant was found.
     */
    public List<String> searchRelevantContext(String question, int limit) {
        if (question == null || question.isBlank()) {
            return List.of();
        }
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null) {
            log.debug("Vector store is not configured; answering without retrieved knowledge.");
            return List.of();
        }
        try {
            List<Document> docs = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(question)
                            .topK(Math.max(1, limit))
                            .similarityThreshold(MIN_SIMILARITY)
                            .build());

            if (docs == null) {
                return List.of();
            }
            return docs.stream()
                    .map(Document::getText)
                    .filter(text -> text != null && !text.isBlank())
                    .toList();
        } catch (Exception ex) {
            log.error("Knowledge search failed, continuing without context", ex);
            return List.of();
        }
    }
}