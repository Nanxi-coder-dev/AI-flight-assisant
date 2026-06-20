package com.example.springtuipiao.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/**
 *
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class Booking {
    private String bookingNumber;

    private LocalDate date;

    private LocalDate bookingTo;

    private Customer customer;

    private String from;

    private String to;

    private BookingStatus bookingStatus;

    private BookingClass bookingClass;

    public Booking(String bookingNumber, LocalDate date, Customer customer, BookingStatus bookingStatus, String from,
                   String to, BookingClass bookingClass) {
        this.bookingNumber = bookingNumber;
        this.date = date;
        this.customer = customer;
        this.bookingStatus = bookingStatus;
        this.from = from;
        this.to = to;
        this.bookingClass = bookingClass;
    }
}
