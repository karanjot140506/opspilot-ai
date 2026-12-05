
package opspilot_backend.ai.service;

import opspilot_backend.incident.entity.Incident;
import opspilot_backend.incident.repository.IncidentRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class IncidentResolutionService {

    private final ChatClient chatClient;
    private final IncidentRepository incidentRepository;
    private final KnowledgeSearchService searchService;

    public IncidentResolutionService(
            ChatClient.Builder chatClientBuilder,
            IncidentRepository incidentRepository,
            KnowledgeSearchService searchService) {

        this.chatClient = chatClientBuilder.build();
        this.incidentRepository = incidentRepository;
        this.searchService = searchService;
    }

    public String resolveIncident(Long incidentId) {

        Incident incident = incidentRepository.findById(incidentId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Incident not found: " + incidentId));

        String incidentQuery = """
                Incident: %s
                Description: %s
                Severity: %s
                Priority: %s
                Affected Service: %s
                """.formatted(
                incident.getTitle(),
                incident.getDescription(),
                incident.getSeverity(),
                incident.getPriority(),
                incident.getServiceName());

        List<KnowledgeSearchResult> results =
                searchService.search(incidentQuery, 5);

        String context;

        if (results.isEmpty()) {
            context = "No relevant knowledge documents were found.";
        } else {
            context = results.stream()
                    .map(result -> """
                            Source: %s
                            Chunk: %d
                            Content: %s
                            """.formatted(
                            result.documentTitle(),
                            result.chunkIndex(),
                            result.content()))
                    .collect(Collectors.joining("\n---\n"));
        }

        String report = chatClient.prompt()

                .system("""
                        You are OpsPilot AI, an experienced Site Reliability
                        Engineer and IT incident resolution copilot.

                        Analyze the supplied incident and retrieved knowledge
                        context carefully.

                        Generate a structured incident resolution report
                        containing:

                        1. Incident summary
                        2. Potential root causes
                        3. Recommended investigation steps
                        4. Step-by-step resolution suggestions
                        5. Preventive measures
                        6. Relevant knowledge sources
                        7. Risks and precautions

                        STRICT ACCURACY RULES:

                        - Never claim a root cause is confirmed without evidence.
                        - Never invent facts about the incident.
                        - Never invent document names or procedures.
                        - Only cite documents explicitly present in the
                          retrieved knowledge context.
                        - Clearly identify when relevant documentation
                          is unavailable.
                        - Use the actual incident title, description,
                          affected service, severity, and priority.
                        - Do not confuse this incident with another incident.
                        - Identify unknown information explicitly.
                        - Avoid unsupported assumptions and unrelated
                          troubleshooting suggestions.

                        DOCUMENTATION RULES:

                        - Only describe a procedure as documented if it
                          explicitly appears in the retrieved context.
                        - Distinguish documented procedures from general
                          technical recommendations.
                        - Never present general recommendations as approved
                          company procedures.
                        - Never assume standard procedures are documented.
                        - Do not generate a Documentation Confidence section.
                          The application will generate that section.

                        SAFETY AND APPROVAL:

                        - Never execute remediation actions.
                        - Never claim to have modified systems or services.
                        - Require human review and approval before remediation.
                        - Highlight potentially disruptive actions and risks.

                        OUTPUT REQUIREMENTS:

                        - Use clear Markdown headings and numbered lists.
                        - Keep recommendations specific to the incident.
                        - Explain when suggestions are general technical advice.
                        - Do not claim that suggested actions have been performed.
                        """)

                .user("""
                        Resolve the following incident:

                        %s

                        Retrieved knowledge base context:

                        %s

                        Generate a practical and accurate
                        incident resolution report.
                        """.formatted(incidentQuery, context))
                .call()
                .content();

        return report + buildDocumentationConfidence(results);
    }

    private String buildDocumentationConfidence(
            List<KnowledgeSearchResult> results) {

        StringBuilder confidence = new StringBuilder();

        confidence.append("\n\n## Documentation Confidence\n\n");

        if (results.isEmpty()) {

            confidence.append(
                    "**Status:** No relevant knowledge documentation found.\n\n");

            confidence.append(
                    "All investigation steps, resolution suggestions, " +
                    "and preventive measures in this report are general " +
                    "technical recommendations. They are not verified " +
                    "against OpsPilot documentation.\n\n");

            confidence.append(
                    "No recommendation should be treated as a documented " +
                    "or approved company procedure.");

        } else {

            confidence.append(
                    "**Status:** Relevant knowledge documents were retrieved.\n\n");

            confidence.append(
                    "The following sources were provided to the AI:\n\n");

            results.stream()
                    .map(KnowledgeSearchResult::documentTitle)
                    .distinct()
                    .forEach(title ->
                            confidence.append("- ")
                                    .append(title)
                                    .append("\n"));

            confidence.append(
                    "\nOnly recommendations explicitly supported by " +
                    "these sources can be considered documented. " +
                    "Other suggestions remain general technical " +
                    "recommendations and require human review.");
        }

        return confidence.toString();
    }
}
