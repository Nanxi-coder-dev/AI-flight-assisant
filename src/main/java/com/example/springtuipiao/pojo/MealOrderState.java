package com.example.springtuipiao.pojo;

/**
 * 餐食订购对话状态机
 * <p>
 * 描述一次餐食订购会话所处的阶段，用于驱动话术与状态流转。
 */
public enum MealOrderState {

    /** S0 空闲：未识别餐食意图 */
    S0_IDLE,

    /** S1 询问中：已识别餐食意图，输出规则/类型列表 */
    S1_INQUIRY,

    /** S2 待补信息：已确认订购，等待乘客姓名、航班编号 */
    S2_WAITING_INFO,

    /** S3 待选类型：信息已就绪，等待用户选择餐食类型 */
    S3_WAITING_TYPE,

    /** S4 已订餐：类型匹配成功并落库 */
    S4_ORDERED,

    /** S5 已取消：订购被取消 */
    S5_CANCELLED
}
