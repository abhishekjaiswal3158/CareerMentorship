package com.ats.chatbot.service;

import com.ats.chatbot.dto.ChatMessageRequest;
import com.ats.chatbot.dto.ChatMessageResponse;
import com.ats.leads.dto.LeadRequest;
import com.ats.leads.dto.LeadResponse;
import com.ats.leads.service.LeadService;
import com.ats.resumes.ai.LlmClientService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatbotServiceTest {

    @Test
    void respondToMessage_formatsJsonProgramSuggestionsAsReadableText() {
        String llmJson = """
                {
                  "response": {
                    "suggestion": {
                      "ifswitchingcompaniesorroles": {
                        "program": "Job Switch Accelerator",
                        "category": "JOB_SWITCH",
                        "details": {
                          "duration": "10 weeks",
                          "price": "7999.00 INR",
                          "direct_enrollment": true
                        }
                      },
                      "next_step": {
                        "for_clarification": "Please request counselling."
                      }
                    }
                  }
                }
                """;

        String reply = getReply(llmJson);

        assertTrue(reply.contains("If switching companies or roles"));
        assertTrue(reply.contains("Job Switch Accelerator"));
        assertTrue(reply.contains("Duration: 10 weeks"));
        assertTrue(reply.contains("Direct Enrollment: Yes"));
        assertTrue(reply.contains("Please request counselling."));
        assertFalse(reply.contains("\"response\""));
        assertFalse(reply.contains("{"));
    }

    @Test
    void respondToMessage_preservesStringInsideJsonWrapper() {
        String llmJson = """
                {
                  "response": "Hello! How can I assist you today? Are you looking for help with resumes, career programs, or anything else related to IT career growth?"
                }
                """;

        String reply = getReply(llmJson);

        assertEquals(
                "Hello! How can I assist you today? Are you looking for help with resumes, career programs, or anything else related to IT career growth?",
                reply);
    }

    @Test
    void respondToMessage_formatsJsonWithLiteralNewlinesInsideMessage() {
        String llmJson = """
                {"response": {
                  "message": "Here are the options:

                - First option
                - Second option"
                }}
                """;

        String reply = getReply(llmJson);

        assertTrue(reply.contains("Here are the options:"));
        assertTrue(reply.contains("- First option\n- Second option"));
        assertFalse(reply.startsWith("- Message:"));
        assertFalse(reply.contains("\"response\""));
        assertFalse(reply.contains("{"));
    }

    @Test
    void respondToMessage_preservesEscapedNewlinesInJsonMessage() {
        String reply = getReply("{\"response\":{\"message\":\"First line\\nSecond line\"}}");

        assertTrue(reply.contains("First line\nSecond line"));
        assertFalse(reply.contains("\\n"));
    }

    @Test
    void respondToMessage_hidesJsonKeysForGreetingAndOptions() {
        String reply = getReply("""
                {
                  "response": {
                    "greeting": "Hi again! How can I assist you today?",
                    "options": [
                      {
                        "option": "Programs Overview",
                        "description": "Check out our IT career programs."
                      }
                    ],
                    "next_step": "Let me know what you're interested in!"
                  }
                }
                """);

        assertTrue(reply.startsWith("Hi again! How can I assist you today?"));
        assertTrue(reply.contains("- Programs Overview — Check out our IT career programs."));
        assertTrue(reply.endsWith("Let me know what you're interested in!"));
        assertFalse(reply.contains("Greeting:"));
        assertFalse(reply.contains("Description:"));
        assertFalse(reply.contains("Next Step:"));
        assertFalse(reply.contains("Response:"));
    }

    @Test
    void respondToMessage_formatsStringArrayInsideJsonWrapper() {
        String reply = getReply("""
                {"response":["Resume review","Program recommendations"]}
                """);

        assertTrue(reply.contains("Resume review"));
        assertTrue(reply.contains("Program recommendations"));
        assertFalse(reply.contains("{"));
    }

    @Test
    void respondToMessage_keepsPlainTextReplyUnchanged() {
        String reply = getReply("I can help you choose a mentorship program.");

        assertEquals("I can help you choose a mentorship program.", reply);
    }

    @Test
    void respondToMessage_usesFallbackWhenJsonHasNoDisplayableValue() {
        String reply = getReply("{\"response\":null}");

        assertFalse(reply.isBlank());
        assertFalse(reply.contains("null"));
    }

    @Test
    void respondToMessage_requestsContactBeforeSavingLead() {
        LeadService leadService = mock(LeadService.class);
        when(leadService.createLead(any(LeadRequest.class))).thenReturn(mock(LeadResponse.class));
        LlmClientService llmClientService = mock(LlmClientService.class);
        when(llmClientService.generate(anyString(), anyString())).thenReturn(
                Optional.of("""
                        {"response":{"message":"I can help with enrollment. If you want, I can ask our team to contact you; sharing a phone or email is optional.","lead_capture":{"action":"ask_contact"}}}
                        """),
                Optional.of("""
                        {"response":{"message":"The Job Switch Accelerator lasts 10 weeks.","lead_capture":{"action":"none"}}}
                        """),
                Optional.of("""
                        {"response":{"message":"Thanks, I will pass this to the team.","lead_capture":{"action":"capture"}}}
                        """));
        ChatbotService service = createService(llmClientService, leadService);
        String sessionId = "lead-flow-" + System.nanoTime();

        ChatMessageResponse prompt = service.respondToMessage(ChatMessageRequest.builder()
                .message("I am interested in enrolling.")
                .sessionId(sessionId)
                .build());

        assertTrue(prompt.getReply().contains("sharing a phone or email is optional"));
        assertFalse(prompt.getReply().contains("lead_capture"));
        verify(leadService, never()).createLead(any(LeadRequest.class));

        ChatMessageResponse followUp = service.respondToMessage(ChatMessageRequest.builder()
                .message("How long is the program?")
                .sessionId(sessionId)
                .build());

        assertEquals("The Job Switch Accelerator lasts 10 weeks.", followUp.getReply());
        verify(leadService, never()).createLead(any(LeadRequest.class));

        ChatMessageResponse confirmation = service.respondToMessage(ChatMessageRequest.builder()
                .message("My number is +91 98765-43210")
                .sessionId(sessionId)
                .build());
        assertEquals("Thanks! I've captured your interest and our team will reach out soon.",
                confirmation.getReply());
        ArgumentCaptor<LeadRequest> leadRequest = ArgumentCaptor.forClass(LeadRequest.class);
        verify(leadService).createLead(leadRequest.capture());
        assertEquals("+919876543210", leadRequest.getValue().getPhone());
        assertNull(leadRequest.getValue().getEmail());
        assertFalse(leadRequest.getValue().isMarketingConsent());
    }

    @Test
    void respondToMessage_acceptsEmailForImmediateLeadCapture() {
        LeadService leadService = mock(LeadService.class);
        when(leadService.createLead(any(LeadRequest.class))).thenReturn(mock(LeadResponse.class));
        LlmClientService llmClientService = mock(LlmClientService.class);
        when(llmClientService.generate(anyString(), anyString())).thenReturn(Optional.of("""
                {"response":{"message":"I will ask the team to contact you.","lead_capture":{"action":"capture"}}}
                """));
        ChatbotService service = createService(llmClientService, leadService);

        ChatMessageResponse confirmation = service.respondToMessage(ChatMessageRequest.builder()
                .message("I want to enroll. You can reach me at alex@example.com")
                .sessionId("lead-email-" + System.nanoTime())
                .build());

        assertEquals("Thanks! I've captured your interest and our team will reach out soon.",
                confirmation.getReply());
        ArgumentCaptor<LeadRequest> leadRequest = ArgumentCaptor.forClass(LeadRequest.class);
        verify(leadService).createLead(leadRequest.capture());
        assertEquals("alex@example.com", leadRequest.getValue().getEmail());
    }

    @Test
    void respondToMessage_asksAboutThePersonAndSavesTheirAnswersWithTheLead() {
        LeadService leadService = mock(LeadService.class);
        when(leadService.createLead(any(LeadRequest.class))).thenReturn(mock(LeadResponse.class));
        LlmClientService llmClientService = mock(LlmClientService.class);
        ArgumentCaptor<String> rules = ArgumentCaptor.forClass(String.class);
        when(llmClientService.generate(rules.capture(), anyString())).thenReturn(
                Optional.of("{\"response\":{\"message\":\"Which role do you want next?\",\"lead_capture\":{\"action\":\"none\"}}}"),
                Optional.of("{\"response\":{\"message\":\"Thanks\",\"lead_capture\":{\"action\":\"capture\"}}}"));
        ChatbotService service = createService(llmClientService, leadService);
        String sessionId = "profile-" + System.nanoTime();

        service.respondToMessage(ChatMessageRequest.builder()
                .message("I have 2 years in support, which program fits me?").sessionId(sessionId).build());
        service.respondToMessage(ChatMessageRequest.builder()
                .message("Java developer. Call me on 9876543210").sessionId(sessionId).build());

        assertTrue(rules.getValue().contains("experience level") && rules.getValue().contains("career goal"));
        ArgumentCaptor<LeadRequest> lead = ArgumentCaptor.forClass(LeadRequest.class);
        verify(leadService).createLead(lead.capture());
        assertTrue(lead.getValue().getMessage().contains("- I have 2 years in support"));
        assertTrue(lead.getValue().getMessage().contains("- Java developer."));
        assertFalse(lead.getValue().getMessage().contains("Which role do you want next?"), "only the visitor's words");
        assertEquals("Software Engineer", lead.getValue().getTargetRole());
    }

    private String getReply(String llmReply) {
        return createService(llmReply, mock(LeadService.class)).respondToMessage(ChatMessageRequest.builder()
                        .message("Which program should I choose?")
                        .sessionId("test-session-" + System.nanoTime())
                        .build())
                .getReply();
    }

    private ChatbotService createService(String llmReply, LeadService leadService) {
        LlmClientService llmClientService = mock(LlmClientService.class);
        when(llmClientService.generate(anyString(), anyString())).thenReturn(Optional.of(llmReply));
        return createService(llmClientService, leadService);
    }

    private ChatbotService createService(LlmClientService llmClientService, LeadService leadService) {
        RagKnowledgeService ragKnowledgeService = mock(RagKnowledgeService.class);
        ProgramLookupToolService programLookupToolService = mock(ProgramLookupToolService.class);

        when(ragKnowledgeService.searchRelevantContext(anyString(), org.mockito.ArgumentMatchers.anyInt()))
                .thenReturn(List.of());
        when(programLookupToolService.getProgramDetails("ALL")).thenReturn("Program data");

        return new ChatbotService(
                ragKnowledgeService,
                llmClientService,
                leadService,
                programLookupToolService,
                new ObjectMapper());
    }
}
