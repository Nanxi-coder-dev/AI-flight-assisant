package com.example.springtuipiao.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 餐食订购对话回复 DTO
 * <p>
 * 前端（Vue3）据此渲染话术，并读取最新航班信息与餐食状态。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MealOrderReply {

    /** 当前对话状态 */
    private MealOrderState state;

    /** 本次处理是否成功（订餐成功 / 正常推进为 true） */
    private boolean success;

    /** 话术文本 */
    private String reply;

    /** 最新餐食订单（S4 已订餐时有值） */
    private MealOrder mealOrder;

    /** 最新航班信息（订餐成功后返回，供前端展示） */
    private BookingDetails booking;
}
