
package opspilot_backend.ai.controller;

import opspilot_backend.ai.service.IncidentAiService;
import opspilot_backend.ai.service.IncidentResolutionService;
import opspilot_backend.ai.service.IncidentResolutionService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "http://localhost:5173")
public class IncidentAiController {

    private final IncidentAiService incidentAiService;
    private final IncidentResolutionService incidentResolutionService;

    public IncidentAiController(IncidentAiService incidentAiService,
            IncidentResolutionService incidentResolutionService) {
        this.incidentAiService = incidentAiService;
        this.incidentResolutionService = incidentResolutionService;
    }

    @PostMapping("/resolve/{incidentId}")
    public ResponseEntity<String> resolveIncident(
            @PathVariable Long incidentId) {

        try {
            String report = incidentResolutionService.resolveIncident(incidentId);
            return ResponseEntity.ok(report);

        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(exception.getMessage());
        }
    }

    @PostMapping("/diagnose")
    public ResponseEntity<String> diagnoseIncident(
            @RequestBody IncidentDiagnosisRequest request) {

        String diagnosis = incidentAiService.diagnoseIncident(
                request.title(),
                request.description(),
                request.severity(),
                request.serviceName());

        return ResponseEntity.ok(diagnosis);
    }

    public record IncidentDiagnosisRequest(
            String title,
            String description,
            String severity,
            String serviceName) {
    }
}
