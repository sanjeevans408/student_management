package com.edusphere.sms.repository;

import com.edusphere.sms.model.Payment;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Sorts;
import org.bson.Document;
import org.bson.types.ObjectId;

import java.util.List;

/**
 * Repository for {@link Payment} documents in {@code payments}.
 */
public class PaymentRepository extends BaseRepository<Payment> {

    protected PaymentRepository() {
        super();
    }

    public PaymentRepository(MongoDatabase database) {
        super(database, MongoSchemaManager.PAYMENTS, Payment.class);
    }

    public PaymentRepository(MongoCollection<Payment> collection) {
        super(collection);
    }

    public List<Payment> findByStudent(ObjectId studentId) {
        return findByFilter(Filters.eq("studentId", studentId), Sorts.descending("paidAt"), 0, 200);
    }

    public List<Payment> findAllSorted() {
        return findByFilter(new Document(), Sorts.descending("paidAt"), 0, 1000);
    }
}
