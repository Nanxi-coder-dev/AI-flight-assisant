// MealRequestResponse.java
package com.example.springtuipiao.pojo;

public class MealRequestResponse {
    private boolean success;
    private String message;
    private MealRequest mealRequest;
    private String confirmationNumber;

    // Constructors
    public MealRequestResponse() {}

    public MealRequestResponse(boolean success, String message) {
        this.success = success;
        this.message = message;
    }

    public MealRequestResponse(boolean success, String message, MealRequest mealRequest) {
        this.success = success;
        this.message = message;
        this.mealRequest = mealRequest;
    }

    // Getters and Setters
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public MealRequest getMealRequest() { return mealRequest; }
    public void setMealRequest(MealRequest mealRequest) { this.mealRequest = mealRequest; }

    public String getConfirmationNumber() { return confirmationNumber; }
    public void setConfirmationNumber(String confirmationNumber) { this.confirmationNumber = confirmationNumber; }
}
