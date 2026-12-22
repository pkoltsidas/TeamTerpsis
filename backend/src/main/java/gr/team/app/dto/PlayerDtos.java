package gr.team.app.dto;

import gr.team.app.model.Player;
import gr.team.app.model.Position;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.Period;

public final class PlayerDtos {

    private PlayerDtos() { }

    public record PlayerRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @Min(1) @Max(99) Integer shirtNumber,
            @NotNull Position position,
            @Size(max = 1000) String photoUrl,
            Boolean active,
            @Past LocalDate birthDate,
            @Size(max = 1000) String bio
    ) { }

    public record PlayerResponse(
            String id, String firstName, String lastName, String fullName,
            Integer shirtNumber, Position position, String positionLabel,
            String photoUrl, boolean active,
            LocalDate birthDate, Integer age, String bio
    ) {
        public static PlayerResponse from(Player p) {
            Integer age = p.getBirthDate() == null ? null : Period.between(p.getBirthDate(), LocalDate.now()).getYears();
            return new PlayerResponse(p.getId(), p.getFirstName(), p.getLastName(), p.getFullName(),
                    p.getShirtNumber(), p.getPosition(), p.getPosition().getLabel(),
                    p.getPhotoUrl(), p.isActive(), p.getBirthDate(), age, p.getBio());
        }

        /** Για επισκέπτες (χωρίς σύνδεση): χωρίς ημερομηνία γέννησης και ηλικία. */
        public PlayerResponse withoutAge() {
            return new PlayerResponse(id, firstName, lastName, fullName, shirtNumber, position, positionLabel,
                    photoUrl, active, null, null, bio);
        }
    }
}
