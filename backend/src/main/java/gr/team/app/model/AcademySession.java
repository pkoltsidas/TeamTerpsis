package gr.team.app.model;

import gr.team.app.model.id.RandomId;
import gr.team.app.model.id.RandomIdGenerator;
import jakarta.persistence.*;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Μία εβδομαδιαία προπόνηση ενός τμήματος: ημέρα, ώρα, γήπεδο. */
@Entity
@Table(name = "academy_sessions")
public class AcademySession {

    @Id
    @RandomId(prefix = "AS")
    @Column(length = RandomIdGenerator.LENGTH)
    private String id;

    @ManyToOne(optional = false)
    private AcademyGroup group;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private DayOfWeek dayOfWeek;

    @Column(nullable = false)
    private LocalTime startTime;

    @Column(nullable = false)
    private LocalTime endTime;

    @Column(length = 120)
    private String venue;

    protected AcademySession() { }

    public AcademySession(DayOfWeek dayOfWeek, LocalTime startTime, LocalTime endTime, String venue) {
        if (!endTime.isAfter(startTime)) {
            throw new IllegalArgumentException("Η ώρα λήξης της προπόνησης πρέπει να είναι μετά την ώρα έναρξης");
        }
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.venue = venue;
    }

    public String getId() { return id; }
    public AcademyGroup getGroup() { return group; }
    void setGroup(AcademyGroup group) { this.group = group; }
    public DayOfWeek getDayOfWeek() { return dayOfWeek; }
    public LocalTime getStartTime() { return startTime; }
    public LocalTime getEndTime() { return endTime; }
    public String getVenue() { return venue; }
}
