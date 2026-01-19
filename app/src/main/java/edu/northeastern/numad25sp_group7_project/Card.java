package edu.northeastern.numad25sp_group7_project;

public class Card {
    private String limit;
    private String paymentDate;
    private double utilization;
    private double rewards;

    public Card() {
        // Default constructor for Firebase
    }

    public Card(String limit, String paymentDate, double utilization, double rewards) {
        this.limit = limit;
        this.paymentDate = paymentDate;
        this.utilization = utilization;
        this.rewards = rewards;
    }

    public String getLimit() {
        return limit;
    }

    public void setLimit(String limit) {
        this.limit = limit;
    }

    public String getPaymentDate() {
        return paymentDate;
    }

    public void setPaymentDate(String paymentDate) {
        this.paymentDate = paymentDate;
    }

    public double getUtilization() {
        return utilization;
    }

    public void setUtilization(double utilization) {
        this.utilization = utilization;
    }

    public double getRewards() {
        return rewards;
    }

    public void setRewards(double rewards) {
        this.rewards = rewards;
    }
}
