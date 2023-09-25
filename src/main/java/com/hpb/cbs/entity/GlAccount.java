package com.hpb.cbs.entity;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import javax.persistence.Table;

/**
 * General ledger account (chart of accounts).
 */
@Entity
@Table(name = "GL_ACCOUNT")
public class GlAccount {

    @Id
    @Column(length = 10)
    private String code;

    @Column(length = 100)
    private String name;

    /** ASSET, LIABILITY, INCOME, EXPENSE */
    @Column(length = 10)
    private String accountClass;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getAccountClass() { return accountClass; }
    public void setAccountClass(String accountClass) { this.accountClass = accountClass; }
}
