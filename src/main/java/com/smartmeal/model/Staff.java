package com.smartmeal.model;

/**
 * A cook / kitchen helper. Staff members do not eat meals in the mess and have
 * no balance - they only have a <em>name</em> and a <em>salary</em>.
 *
 * <p>
 * SYLLABUS ----- Design trade-off in hierarchical modeling (Final):
 * We deliberately did NOT make {@code Staff} extend {@code Member}, although
 * that would have saved code. Staff have <em>no meals</em> and <em>no month-end
 * balance</em>, so inheriting {@code Member} would expose meaningless methods
 * ({@code addMeals()}, {@code getDueAmount()}) - a classic "refused bequest"
 * smell. Instead {@code Staff} extends {@code User} directly. This is the
 * trade-off: more shared code (extend Member) vs. a cleaner, truthful model
 * (extend User). We chose the truthful model.
 * </p>
 *
 * <p>
 * SYLLABUS ----- Types of Inheritance: {@code User} has TWO direct children
 * classes chains ({@code Admin}, {@code Member}) and a third direct child
 * {@code Staff} - that is <em>hierarchical</em> inheritance. Java does NOT
 * support multiple inheritance of classes (no diamond problem); multiple
 * inheritance is achieved through interfaces.
 * </p>
 */
public class Staff extends User {

    private static final long serialVersionUID = 1L;

    /** MONTHLY, DAILY, SHIFT ... kept simple as a String for beginners. */
    private String jobTitle;

    private java.math.BigDecimal monthlySalary = java.math.BigDecimal.ZERO;

    public Staff(String username, String passwordHash, String fullName, String phone, String jobTitle) {
        super(username, passwordHash, fullName, phone);
        this.jobTitle = jobTitle;
    }

    public Staff(Long id, String username, String passwordHash, String fullName,
            String phone, String jobTitle, java.math.BigDecimal monthlySalary) {
        super(id, username, passwordHash, fullName, phone);
        this.jobTitle = jobTitle;
        this.monthlySalary = monthlySalary == null ? java.math.BigDecimal.ZERO : monthlySalary;
    }

    @Override
    public String getRoleName() {
        return "STAFF";
    }

    @Override
    public String getDashboardTitle() {
        return "Staff Dashboard - " + getFullName();
    }

    @Override
    public String describePermissions() {
        return "Staff can log in and see the mess's daily menu and announcements only.";
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public void setJobTitle(String jobTitle) {
        this.jobTitle = jobTitle;
    }

    public java.math.BigDecimal getMonthlySalary() {
        return monthlySalary;
    }

    public void setMonthlySalary(java.math.BigDecimal monthlySalary) {
        this.monthlySalary = monthlySalary;
    }

    @Override
    public String toString() {
        return "Staff{" + super.toString() + ", job='" + jobTitle + "'}";
    }
}
