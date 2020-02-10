package com.hpb.cbs.dto;

import com.hpb.cbs.entity.Customer;

public class CustomerDto {

    private Long id;
    private String customerNumber;
    private String firstName;
    private String lastName;
    private String fullName;
    private String email;
    private String phone;
    private String username;
    private String kycStatus;

    public static CustomerDto fromEntity(Customer c) {
        CustomerDto d = new CustomerDto();
        d.id = c.getId();
        d.customerNumber = c.getCustomerNumber();
        d.firstName = c.getFirstName();
        d.lastName = c.getLastName();
        d.fullName = c.getFullName();
        d.email = c.getEmail();
        d.phone = c.getPhone();
        d.username = c.getUsername();
        d.kycStatus = c.getKycStatus();
        return d;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCustomerNumber() { return customerNumber; }
    public void setCustomerNumber(String customerNumber) { this.customerNumber = customerNumber; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getKycStatus() { return kycStatus; }
    public void setKycStatus(String kycStatus) { this.kycStatus = kycStatus; }
}
