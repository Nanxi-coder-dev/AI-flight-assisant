package com.example.springtuipiao.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class BookingRequest {
    private String name;
    private LocalDate date;
    private String from;
    private String to;
    private String bookingClass;
    private String email;
    private String phone;
    private String idNumber;
}