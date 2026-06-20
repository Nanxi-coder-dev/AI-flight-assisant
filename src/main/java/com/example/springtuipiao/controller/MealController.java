// MealController.java
package com.example.springtuipiao.controller;

import com.example.springtuipiao.pojo.MealRequest;
import com.example.springtuipiao.pojo.MealRequestResponse;
import com.example.springtuipiao.service.MealService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/meals")
public class MealController {

    @Autowired
    private MealService mealService;

    /**
     * 申请特殊餐食
     */
    @PostMapping("/request")
    public ResponseEntity<MealRequestResponse> requestSpecialMeal(@RequestBody MealRequest mealRequest) {
        MealRequestResponse response = mealService.requestSpecialMeal(mealRequest);
        return ResponseEntity.ok(response);
    }

    /**
     * 查询特殊餐食申请状态
     */
    @GetMapping("/status/{bookingNumber}")
    public ResponseEntity<MealRequestResponse> getMealStatus(@PathVariable String bookingNumber) {
        MealRequestResponse response = mealService.getMealRequest(bookingNumber);
        return ResponseEntity.ok(response);
    }

    /**
     * 取消特殊餐食申请
     */
    @DeleteMapping("/cancel/{bookingNumber}")
    public ResponseEntity<MealRequestResponse> cancelMealRequest(@PathVariable String bookingNumber) {
        MealRequestResponse response = mealService.cancelMealRequest(bookingNumber);
        return ResponseEntity.ok(response);
    }

    /**
     * 获取所有可用的特殊餐食选项
     */
    @GetMapping("/options")
    public ResponseEntity<List<Map<String, String>>> getMealOptions() {
        List<Map<String, String>> options = mealService.getAvailableMealOptions();
        return ResponseEntity.ok(options);
    }

    /**
     * 检查预订是否有特殊餐食申请
     */
    @GetMapping("/check/{bookingNumber}")
    public ResponseEntity<MealRequestResponse> checkMealRequest(@PathVariable String bookingNumber) {
        MealRequestResponse response = mealService.getMealRequest(bookingNumber);
        if (!response.isSuccess()) {
            response.setMessage("该预订暂无特殊餐食申请");
        }
        return ResponseEntity.ok(response);
    }
}