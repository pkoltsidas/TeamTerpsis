package gr.team.app.mail;

/** Ένα email προς αποστολή: πάντα με απλό κείμενο και HTML (για όσους clients δεν δείχνουν HTML). */
public record EmailMessage(String to, String subject, String text, String html) { }
