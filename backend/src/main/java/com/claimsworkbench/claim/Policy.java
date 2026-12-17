package com.claimsworkbench.claim;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "policy")
public class Policy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String policyNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LineOfBusiness lineOfBusiness;

    @Column(nullable = false)
    private String market;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal coverLimit;

    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    protected Policy() {
    }

    Policy(String policyNumber, LineOfBusiness lineOfBusiness, String market, String currency,
           BigDecimal coverLimit, LocalDate startDate, LocalDate endDate) {
        this.policyNumber = policyNumber;
        this.lineOfBusiness = lineOfBusiness;
        this.market = market;
        this.currency = currency;
        this.coverLimit = coverLimit;
        this.startDate = startDate;
        this.endDate = endDate;
    }

    public Long getId() { return id; }
    public String getPolicyNumber() { return policyNumber; }
    public LineOfBusiness getLineOfBusiness() { return lineOfBusiness; }
    public String getMarket() { return market; }
    public String getCurrency() { return currency; }
    public BigDecimal getCoverLimit() { return coverLimit; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
}
