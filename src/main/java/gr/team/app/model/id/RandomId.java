package gr.team.app.model.id;

import org.hibernate.annotations.IdGeneratorType;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Primary key: τα αρχικά του πίνακα (2 κεφαλαία λατινικά) + 10 τυχαία ψηφία = 12 χαρακτήρες,
 * π.χ. TM4829301746 για ομάδα. Φτιάχνεται τη στιγμή της αποθήκευσης.
 */
@IdGeneratorType(RandomIdGenerator.class)
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.FIELD, ElementType.METHOD})
public @interface RandomId {

    /** Τα αρχικά του πίνακα, π.χ. "TM" για teams. */
    String prefix();
}
