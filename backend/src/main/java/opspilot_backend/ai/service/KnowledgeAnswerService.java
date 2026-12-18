package opspilot_backend.ai.service;

import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class KnowledgeAnswerService {

    private static final String GENERAL_GUIDANCE_FOOTER =
            "General AI guidance — not verified against your internal documentation.";
    private static final String KNOWLEDGE_BASE_FOOTER =
            "Answer based on your OpsPilot knowledge base.";

    private final ChatClient chatClient;
    private final KnowledgeSearchService searchService;

    public KnowledgeAnswerService(
            ChatClient.Builder chatClientBuilder,
            KnowledgeSearchService searchService) {

        this.chatClient = chatClientBuilder.build();
        this.searchService = searchService;
    }

    public String askQuestion(String question) {

        List<KnowledgeSearchResult> results =
                searchService.search(question, 5);

        if (results.isEmpty()) {
            String answer = chatClient.prompt()
                    .system("""
                            You are OpsPilot AI, an expert IT operations
                            and Site Reliability Engineering assistant.

                            The OpsPilot knowledge base returned no relevant
                            documents for this question. Provide GENERAL,
                            industry-standard troubleshooting guidance only.

                            Rules:
                            1. Start by clearly stating: "General guidance — no matching OpsPilot documentation was found."
                            2. Never claim that a step, policy, system, vendor, or configuration is specific to this organization.
                            3. Do not invent internal hostnames, dashboards, credentials, owners, or architecture.
                            4. Give a practical, ordered checklist with safe diagnostic steps.
                            5. Include relevant cautions before any disruptive action.
                            6. Ask for sanitized error codes/log excerpts when more detail is needed.
                            """)
                    .user(question)
                    .call()
                    .content();
            return appendProvenance(answer, GENERAL_GUIDANCE_FOOTER);
        }

        String context = results.stream()
                .map(result -> """
                        Source: %s
                        Chunk: %d
                        Content: %s
                        """.formatted(
                        result.documentTitle(),
                        result.chunkIndex(),
                        result.content()
                ))
                .collect(Collectors.joining("\n---\n"));

        String answer = chatClient.prompt()
                .system("""
                        You are OpsPilot AI, an expert IT operations
                        and Site Reliability Engineering assistant.

                        Answer questions using ONLY the supplied
                        knowledge base context.

                        Rules:
                        1. Do not invent facts or troubleshooting steps.
                        2. If the context does not contain enough
                           information, clearly say so.
                        3. Give practical, structured answers.
                        4. Mention the source document names.
                        5. Clearly distinguish documented facts
                           from information that is unavailable.
                        """)
                .user("""
                        Knowledge base context:

                        %s

                        User question:
                        %s

                        Provide an accurate answer based only
                        on the supplied context.
                        """.formatted(context, question))
                .call()
                .content();
        return appendProvenance(answer, KNOWLEDGE_BASE_FOOTER);
    }

    private String appendProvenance(String answer, String footer) {
        if (answer == null || answer.isBlank()) {
            return footer;
        }
        return answer.strip() + "\n\n" + footer;
    }
}
