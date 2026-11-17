package com.example.springtuipiao.service;

import com.example.springtuipiao.pojo.MealOrder;
import com.example.springtuipiao.pojo.MealOrderStatus;
import com.example.springtuipiao.pojo.MealRequest;
import com.example.springtuipiao.pojo.MealRequestResponse;
import com.example.springtuipiao.pojo.SpecialMeal;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class MealService {

    private final Map<String, MealRequest> mealRequests = new ConcurrentHashMap<>();

    /** 餐食订单内存存储：key = bookingNumber */
    private final Map<String, MealOrder> mealOrders = new ConcurrentHashMap<>();

    /**
     * 申请特殊餐食
     */
    public MealRequestResponse requestSpecialMeal(MealRequest mealRequest) {
        try {
            // 简化验证，直接通过申请
            mealRequest.setRequestTime(LocalDateTime.now());
            mealRequest.setStatus("CONFIRMED");

            // 保存申请
            mealRequests.put(mealRequest.getBookingNumber(), mealRequest);

            // 生成确认号
            String confirmationNumber = "ML" + System.currentTimeMillis() + new Random().nextInt(1000);

            MealRequestResponse response = new MealRequestResponse(true,
                    "特殊餐食申请已成功提交！餐食类型：" + mealRequest.getMealType().getChineseName());
            response.setMealRequest(mealRequest);
            response.setConfirmationNumber(confirmationNumber);

            return response;
        } catch (Exception e) {
            return new MealRequestResponse(false, "申请处理失败: " + e.getMessage());
        }
    }

    /**
     * 获取特殊餐食申请详情
     */
    public MealRequestResponse getMealRequest(String bookingNumber) {
        MealRequest mealRequest = mealRequests.get(bookingNumber);
        if (mealRequest != null) {
            return new MealRequestResponse(true, "已找到特殊餐食申请", mealRequest);
        } else {
            return new MealRequestResponse(false, "未找到该预订的特殊餐食申请");
        }
    }

    /**
     * 取消特殊餐食申请
     */
    public MealRequestResponse cancelMealRequest(String bookingNumber) {
        MealRequest mealRequest = mealRequests.get(bookingNumber);
        if (mealRequest != null) {
            mealRequests.remove(bookingNumber);
            return new MealRequestResponse(true, "特殊餐食申请已成功取消");
        } else {
            return new MealRequestResponse(false, "未找到该预订的特殊餐食申请");
        }
    }

    /**
     * 获取所有可用的特殊餐食选项
     */
    public List<Map<String, String>> getAvailableMealOptions() {
        List<Map<String, String>> options = new ArrayList<>();

        for (SpecialMeal meal : SpecialMeal.values()) {
            Map<String, String> option = new HashMap<>();
            option.put("englishName", meal.getEnglishName());
            option.put("chineseName", meal.getChineseName());
            option.put("category", getMealCategory(meal));
            options.add(option);
        }

        return options;
    }

    /**
     * 获取餐食分类
     */
    private String getMealCategory(SpecialMeal meal) {
        switch (meal) {
            case VEGETARIAN:
            case VEGAN:
            case GLUTEN_FREE:
            case LOW_FAT:
            case LOW_SODIUM:
                return "饮食类";
            case MUSLIM:
            case HINDU:
            case KOSHER:
                return "宗教类";
            case DIABETIC:
            case BLAND:
                return "医疗类";
            case CHILDREN:
            case INFANT:
                return "儿童类";
            default:
                return "其他";
        }
    }

    /**
     * 查询餐食订单
     *
     * @param bookingNumber 预订号
     * @return 订单，不存在时返回 null
     */
    public MealOrder getMealOrder(String bookingNumber) {
        return mealOrders.get(bookingNumber);
    }

    /**
     * 保存（新增或覆盖更新）餐食订单
     *
     * @param mealOrder 餐食订单
     * @return 已保存的订单
     */
    public MealOrder saveMealOrder(MealOrder mealOrder) {
        if (mealOrder.getOrderTime() == null) {
            mealOrder.setOrderTime(LocalDateTime.now());
        }
        mealOrders.put(mealOrder.getBookingNumber(), mealOrder);
        return mealOrder;
    }

    /**
     * 取消餐食订单
     *
     * @param bookingNumber 预订号
     * @return 取消后的订单，不存在时返回 null
     */
    public MealOrder cancelMealOrder(String bookingNumber) {
        MealOrder order = mealOrders.get(bookingNumber);
        if (order == null) {
            return null;
        }
        order.setStatus(MealOrderStatus.CANCELLED);
        mealOrders.put(bookingNumber, order);
        return order;
    }
}