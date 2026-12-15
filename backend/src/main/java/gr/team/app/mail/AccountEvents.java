package gr.team.app.mail;

import java.time.Duration;

/**
 * Γεγονότα λογαριασμού που στέλνουν email. Δημοσιεύονται μέσα στη συναλλαγή και τα email φεύγουν
 * μόνο αφού γίνει commit (βλ. {@link AccountEmailListener}).
 */
public final class AccountEvents {

    private AccountEvents() { }

    public record UserRegistered(String email, String fullName) { }

    public record PasswordResetRequested(String email, String fullName, String link, Duration validFor) { }

    /** signedOutEverywhere: true όταν άλλαξε μέσω συνδέσμου επαναφοράς (ακυρώθηκαν όλες οι συνδέσεις). */
    public record PasswordChanged(String email, String fullName, boolean signedOutEverywhere) { }
}
