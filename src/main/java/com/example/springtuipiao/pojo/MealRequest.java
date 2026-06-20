// MealRequest.java
package com.example.springtuipiao.pojo;

import java.time.LocalDateTime;

public class MealRequest {
    private String bookingNumber;
    private SpecialMeal mealType;
    private String passengerName;
    private LocalDateTime requestTime;
    private String flightNumber;
    private LocalDateTime flightDate;
    private String status; // PENDING, CONFIRMED, CANCELLED

    // Constructors
    public MealRequest() {}

    public MealRequest(String bookingNumber, SpecialMeal mealType, String passengerName) {
        this.bookingNumber = bookingNumber;
        this.mealType = mealType;
        this.passengerName = passengerName;
        this.requestTime = LocalDateTime.now();
        this.status = "PENDING";
    }

    // Getters and Setters
    public String getBookingNumber() { return bookingNumber; }
    public void setBookingNumber(String bookingNumber) { this.bookingNumber = bookingNumber; }

    public SpecialMeal getMealType() { return mealType; }
    public void setMealType(SpecialMeal mealType) { this.mealType = mealType; }

    public String getPassengerName() { return passengerName; }
    public void setPassengerName(String passengerName) { this.passengerName = passengerName; }

    public LocalDateTime getRequestTime() { return requestTime; }
    public void setRequestTime(LocalDateTime requestTime) { this.requestTime = requestTime; }

    public String getFlightNumber() { return flightNumber; }
    public void setFlightNumber(String flightNumber) { this.flightNumber = flightNumber; }

    public LocalDateTime getFlightDate() { return flightDate; }
    public void setFlightDate(LocalDateTime flightDate) { this.flightDate = flightDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
