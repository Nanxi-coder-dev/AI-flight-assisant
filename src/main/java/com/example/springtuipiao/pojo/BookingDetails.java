package com.example.springtuipiao.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 预订详情响应DTO
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class BookingDetails {
    private String bookingNumber;
    private String name;
    private LocalDate date;
    private BookingStatus bookingStatus;
    private String from;
    private String to;
    private String bookingClass;
    private String email;
    private String phone;
    private String idNumber;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;

    // 简化构造函数，用于兼容现有代码
    public BookingDetails(String bookingNumber, String name, LocalDate date,
                          BookingStatus bookingStatus, String from, String to, String bookingClass) {
        this.bookingNumber = bookingNumber;
        this.name = name;
        this.date = date;
        this.bookingStatus = bookingStatus;
        this.from = from;
        this.to = to;
        this.bookingClass = bookingClass;
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }
}