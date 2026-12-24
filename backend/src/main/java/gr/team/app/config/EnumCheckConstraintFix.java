package gr.team.app.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.util.List;

/**
 * Στο PostgreSQL το Hibernate φτιάχνει, μαζί με τον πίνακα, έναν έλεγχο (CHECK) με τις τιμές που είχε τότε
 * κάθε enum. Με {@code ddl-auto=update} ο έλεγχος δεν ενημερώνεται, οπότε μια νέα τιμή (π.χ. PENALTY_SAVED)
 * θα απορριπτόταν. Στην εκκίνηση σβήνουμε αυτούς τους ελέγχους· τις τιμές τις ελέγχει ήδη η Java.
 * Αν δεν υπάρχουν (ή η βάση δεν είναι PostgreSQL), δεν κάνει τίποτα.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class EnumCheckConstraintFix implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EnumCheckConstraintFix.class);

    /** [πίνακας, στήλη] με enum που αποκτά νέες τιμές. */
    private static final List<String[]> COLUMNS = List.of(
            new String[]{"match_events", "event_type"},
            new String[]{"point_entries", "reason"},
            new String[]{"payments", "status"},
            new String[]{"announcements", "section"});

    private final DataSource dataSource;
    private final JdbcTemplate jdbc;

    public EnumCheckConstraintFix(DataSource dataSource) {
        this.dataSource = dataSource;
        this.jdbc = new JdbcTemplate(dataSource);
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        try (Connection c = dataSource.getConnection()) {
            if (!"PostgreSQL".equalsIgnoreCase(c.getMetaData().getDatabaseProductName())) return;
        }
        for (String[] col : COLUMNS) {
            List<String> names = jdbc.queryForList("""
                    select c.conname from pg_constraint c
                    join pg_class t on t.oid = c.conrelid
                    where t.relname = ? and c.contype = 'c' and pg_get_constraintdef(c.oid) like ?
                    """, String.class, col[0], "%" + col[1] + "%");
            for (String name : names) {
                jdbc.execute("alter table " + col[0] + " drop constraint \"" + name.replace("\"", "\"\"") + "\"");
                log.info("Σβήστηκε ο έλεγχος {} του {}.{} (νέες τιμές enum)", name, col[0], col[1]);
            }
        }
    }
}
