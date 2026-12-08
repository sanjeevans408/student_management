package com.edusphere.sms.model;

import org.bson.codecs.pojo.annotations.BsonId;
import org.bson.types.ObjectId;

import java.time.Instant;

/**
 * Fee payment transaction document stored in the {@code payments} collection.
 */
public class Payment {

    @BsonId
    private ObjectId id;
    private String receiptNumber;
    private ObjectId studentId;
    private ObjectId feeId;
    private double amountPaid;
    private String paymentMethod;
    private String status;
    private String transactionRef;
    private ObjectId collectedByUserId;
    private Instant paidAt;
    private String remarks;
    private boolean demo = false;

    public Payment() {
    }

    public ObjectId getId() {
        return id;
    }

    public void setId(ObjectId id) {
        this.id = id;
    }

    public String getReceiptNumber() {
        return receiptNumber;
    }

    public void setReceiptNumber(String receiptNumber) {
        this.receiptNumber = receiptNumber;
    }

    public ObjectId getStudentId() {
        return studentId;
    }

    public void setStudentId(ObjectId studentId) {
        this.studentId = studentId;
    }

    public ObjectId getFeeId() {
        return feeId;
    }

    public void setFeeId(ObjectId feeId) {
        this.feeId = feeId;
    }

    public double getAmountPaid() {
        return amountPaid;
    }

    public void setAmountPaid(double amountPaid) {
        this.amountPaid = amountPaid;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTransactionRef() {
        return transactionRef;
    }

    public void setTransactionRef(String transactionRef) {
        this.transactionRef = transactionRef;
    }

    public ObjectId getCollectedByUserId() {
        return collectedByUserId;
    }

    public void setCollectedByUserId(ObjectId collectedByUserId) {
        this.collectedByUserId = collectedByUserId;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(Instant paidAt) {
        this.paidAt = paidAt;
    }

    public String getRemarks() {
        return remarks;
    }

    public void setRemarks(String remarks) {
        this.remarks = remarks;
    }

    public boolean isDemo() {
        return demo;
    }

    public void setDemo(boolean demo) {
        this.demo = demo;
    }
}
