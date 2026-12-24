package gr.team.app.model;

import gr.team.app.enums.Position;
import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.LocalDate;

/**
 * Παίκτης του ρόστερ. Είναι ξεχωριστό από τον AppUser: το ρόστερ το φτιάχνει
 * ο admin και ένας παίκτης δεν χρειάζεται να έχει λογαριασμό για να εμφανίζεται.
 */
@Entity
@Table(name = "players")
public class Player {

    @Id
    @RandomId(prefix = "PL")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @Column(nullable = false)
    private String firstName;

    @Column(nullable = false)
    private String lastName;

    private Integer shirtNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "player_position", nullable = false)
    private Position position;

    private String photoUrl;

    /** Προαιρετική· από αυτή βγαίνει η ηλικία. */
    private LocalDate birthDate;

    /** Λίγα λόγια για τον παίκτη (προαιρετικό). */
    @Column(length = 1000)
    private String bio;

    /** false = έφυγε από την ομάδα· κρύβεται από το ρόστερ χωρίς να σβηστεί. */
    private boolean active = true;

    protected Player() { }

    public Player(String firstName, String lastName, Integer shirtNumber, Position position) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.shirtNumber = shirtNumber;
        this.position = position;
    }

    public String getFullName() { return firstName + " " + lastName; }

    public String getId() { return id; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public Integer getShirtNumber() { return shirtNumber; }
    public void setShirtNumber(Integer shirtNumber) { this.shirtNumber = shirtNumber; }
    public Position getPosition() { return position; }
    public void setPosition(Position position) { this.position = position; }
    public String getPhotoUrl() { return photoUrl; }
    public void setPhotoUrl(String photoUrl) { this.photoUrl = photoUrl; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getBio() { return bio; }
    public void setBio(String bio) { this.bio = bio; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
}
