package com.celso.agentdemo;

import java.util.Objects;

/** Contact and employer details used for scoring and invitation personalization. */
public class Lead {

    /** Full name of the recipient. */
    private final String name;
    /** Job title used for scoring. */
    private final String role;
    /** Employer name used in the invitation. */
    private final String company;
    /** Number of employees used for scoring. */
    private final int companySize;

    /**
     * Creates a lead and trims the three text fields.
     *
     * @param name full name of the recipient
     * @param role job title used for scoring
     * @param company employer name
     * @param companySize nonnegative employee count
     * @throws NullPointerException if a text field is null
     * @throws IllegalArgumentException if a text field is blank or the employee count is negative
     */
    public Lead(String name,
                String role,
                String company,
                int companySize) {

        this.name = validate(name, "name");
        this.role = validate(role, "role");
        this.company = validate(company, "company");

        if (companySize < 0) {
            throw new IllegalArgumentException(
                    "companySize cannot be negative");
        }

        this.companySize = companySize;
    }

    /**
     * Checks a required text field and trims its value.
     *
     * @param value text supplied to the constructor
     * @param field field name to include in the error message
     * @return trimmed text
     * @throws NullPointerException if the value is null
     * @throws IllegalArgumentException if the value is blank
     */
    private String validate(String value, String field) {

        Objects.requireNonNull(
                value,
                field + " cannot be null"
        );

        if (value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " cannot be blank"
            );
        }

        return value.trim();
    }

    /** {@return the full name used to address the lead} */
    public String getName() {
        return name;
    }

    /** {@return the job title used for scoring} */
    public String getRole() {
        return role;
    }

    /** {@return the employer name used in the invitation} */
    public String getCompany() {
        return company;
    }

    /** {@return the number of employees} */
    public int getCompanySize() {
        return companySize;
    }
}
