package com.example.springtuipiao.pojo;

/**
 * 餐食订单状态枚举
 * <p>
 * 用于餐食订购模块，标识一份餐食订单的生命周期状态。
 */
public enum MealOrderStatus {

    /** 未订餐 */
    NOT_ORDERED,

    /** 已订餐 */
    ORDERED,

    /** 已取消 */
    CANCELLED,

    /** 失败 */
    FAILED
}
