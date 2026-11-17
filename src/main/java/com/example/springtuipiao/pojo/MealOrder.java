package com.example.springtuipiao.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 餐食订单实体
 * <p>
 * 一人一餐：一份订单绑定一位乘客的一个餐食类型，以预订号（bookingNumber）为唯一键。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MealOrder {

    /** 预订号（复用现有 bookingNumber 作为标识） */
    private String bookingNumber;

    /** 乘客姓名 */
    private String passengerName;

    /** 已选餐食类型 */
    private SpecialMeal mealType;

    /** 订单状态 */
    private MealOrderStatus status;

    /** 下单时间 */
    private LocalDateTime orderTime;
}
