package in.ac.bmsce.bmsathi.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.Map;

public final class ChatDtos {

    private ChatDtos() {}

    public record ChatRequest(
            @NotBlank(message = "Please enter a question.")
            String question,
            Long sessionId,
            String clientKey
    ) {}

    public record ChatLink(String label, String to, boolean external) {}

    public record MapHighlight(
            String blockKey,
            String blockName,
            String floorKey,
            String floorName,
            String roomId,
            String roomNo,
            String label,
            String note
    ) {}

    public record ChatReply(
            String answer,
            String source,
            List<String> sources,
            List<ChatLink> links,
            List<MapHighlight> mapHighlights,
            boolean demoMode
    ) {}

    public record ImportReport(
            String fileName,
            String fileType,
            int recordsFound,
            int recordsImported,
            int duplicatesSkipped,
            int invalidRecords,
            int needsReview,
            List<String> notes,
            List<String> errors,
            Map<String, Object> extra
    ) {}
}
