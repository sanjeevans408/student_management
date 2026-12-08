package com.edusphere.sms.model;

/**
 * Embedded guardian contact document stored inside {@link Student}.
 */
public class Guardian {

    private String name;
    private String relationship;
    private String phone;
    private String email;
    private String address;

    public Guardian() {
    }

    public Guardian(String name, String relationship, String phone, String email, String address) {
        this.name = name;
        this.relationship = relationship;
        this.phone = phone;
        this.email = email;
        this.address = address;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRelationship() {
        return relationship;
    }

    public void setRelationship(String relationship) {
        this.relationship = relationship;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}
