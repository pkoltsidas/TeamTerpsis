package gr.team.app.audit;

import org.bson.Document;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.index.Index;
import org.springframework.data.mongodb.core.index.IndexOperations;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

/**
 * Η μόνη κλάση που μιλάει με τη MongoDB. Οι εγγραφές φτάνουν εδώ ήδη χωρίς μυστικά (βλ. {@link PaymentAudit}).
 * Στα tests αντικαθίσταται από mock.
 */
@Component
public class AuditWriter {

    private static final Logger log = LoggerFactory.getLogger(AuditWriter.class);

    private final MongoTemplate mongo;

    public AuditWriter(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    public void write(PaymentAuditEntry entry) {
        mongo.insert(entry);
    }

    /** Οι εγγραφές μιας πληρωμής με χρονική σειρά (το πολύ limit). */
    public List<PaymentAuditEntry> findByPaymentId(String paymentId, int limit) {
        Query q = Query.query(Criteria.where("paymentId").is(paymentId)).with(Sort.by("at")).limit(limit);
        return mongo.find(q, PaymentAuditEntry.class);
    }

    /**
     * Indexes για τις αναζητήσεις (paymentId, orderCode, transactionId) και φθίνον στο «at», που είναι και
     * TTL: η Mongo σβήνει μόνη της ό,τι είναι παλαιότερο από retentionDays. Αν άλλαξε ο χρόνος διατήρησης,
     * ενημερώνεται ο υπάρχων TTL index (collMod) αντί να αποτύχει.
     */
    public void ensureIndexes(int retentionDays) {
        IndexOperations ops = mongo.indexOps(PaymentAuditEntry.class);
        ops.ensureIndex(new Index().on("paymentId", Sort.Direction.ASC));
        ops.ensureIndex(new Index().on("orderCode", Sort.Direction.ASC));
        ops.ensureIndex(new Index().on("transactionId", Sort.Direction.ASC));
        Duration ttl = Duration.ofDays(retentionDays);
        try {
            ops.ensureIndex(new Index().on("at", Sort.Direction.DESC).expire(ttl));
        } catch (DataAccessException conflict) {
            mongo.executeCommand(new Document("collMod", PaymentAuditEntry.COLLECTION)
                    .append("index", new Document("keyPattern", new Document("at", -1))
                            .append("expireAfterSeconds", ttl.toSeconds())));
            log.info("Audit πληρωμών: νέος χρόνος διατήρησης {} μέρες", retentionDays);
        }
    }
}
