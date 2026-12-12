package opspilot_backend.ai.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@Validated
@ConfigurationProperties(prefix = "app.knowledge.ingestion")
public class KnowledgeIngestionProperties {
    @Min(1)
    private int maxPdfPages = 250;

    @Min(1)
    private int maxExtractedTextCharacters = 500_000;

    @Min(1)
    private int maxChunks = 750;

    public int getMaxPdfPages() { return maxPdfPages; }
    public void setMaxPdfPages(int maxPdfPages) { this.maxPdfPages = maxPdfPages; }
    public int getMaxExtractedTextCharacters() { return maxExtractedTextCharacters; }
    public void setMaxExtractedTextCharacters(int maxExtractedTextCharacters) { this.maxExtractedTextCharacters = maxExtractedTextCharacters; }
    public int getMaxChunks() { return maxChunks; }
    public void setMaxChunks(int maxChunks) { this.maxChunks = maxChunks; }
}
