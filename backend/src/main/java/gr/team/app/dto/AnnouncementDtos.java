package gr.team.app.dto;

import gr.team.app.model.Announcement;
import gr.team.app.enums.NewsSection;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public final class AnnouncementDtos {

    private AnnouncementDtos() { }

    public record AnnouncementRequest(
            @NotBlank @Size(max = 200) String title,
            @NotBlank @Size(max = 20000) String body,
            @Size(max = 1000) String imageUrl,
            boolean pinned,
            /** Ομάδα ή ακαδημία· χωρίς τιμή → ομάδα. */
            NewsSection section
    ) { }

    public record AnnouncementResponse(
            String id, String title, String body, String imageUrl,
            boolean pinned, NewsSection section, String authorName, Instant createdAt
    ) {
        public static AnnouncementResponse from(Announcement a) {
            return new AnnouncementResponse(a.getId(), a.getTitle(), a.getBody(), a.getImageUrl(),
                    a.isPinned(), a.getSection(), a.getAuthor().getFullName(), a.getCreatedAt());
        }
    }
}
