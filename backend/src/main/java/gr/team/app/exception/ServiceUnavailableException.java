package gr.team.app.exception;

/** Μια βοηθητική υπηρεσία (π.χ. η Mongo του audit) δεν απαντά: 503, το υπόλοιπο app δουλεύει κανονικά. */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message) { super(message); }
}
