package gr.team.app.model.id;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.generator.BeforeExecutionGenerator;
import org.hibernate.generator.EventType;
import org.hibernate.generator.EventTypeSets;
import org.hibernate.id.factory.spi.CustomIdGeneratorCreationContext;

import java.lang.reflect.Member;
import java.security.SecureRandom;
import java.util.EnumSet;

/**
 * Φτιάχνει το id πριν το INSERT: αρχικά πίνακα + 10 τυχαία ψηφία (με μηδενικά μπροστά αν χρειάζεται).
 * SecureRandom: τα ids δεν μαντεύονται.
 */
public class RandomIdGenerator implements BeforeExecutionGenerator {

    public static final int DIGITS = 10;
    public static final int LENGTH = 2 + DIGITS;
    private static final long BOUND = 10_000_000_000L; // 10^10

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String prefix;

    public RandomIdGenerator(RandomId config, Member member, CustomIdGeneratorCreationContext context) {
        this.prefix = checkPrefix(config.prefix());
    }

    /** π.χ. next("TM") → "TM0482930174". */
    public static String next(String prefix) {
        return checkPrefix(prefix) + String.format("%010d", RANDOM.nextLong(BOUND));
    }

    private static String checkPrefix(String prefix) {
        if (prefix == null || !prefix.matches("[A-Z]{2}")) {
            throw new IllegalArgumentException("Το prefix του id πρέπει να είναι 2 κεφαλαία λατινικά γράμματα: " + prefix);
        }
        return prefix;
    }

    @Override
    public Object generate(SharedSessionContractImplementor session, Object owner, Object currentValue, EventType eventType) {
        return next(prefix);
    }

    @Override
    public EnumSet<EventType> getEventTypes() {
        return EventTypeSets.INSERT_ONLY;
    }
}
