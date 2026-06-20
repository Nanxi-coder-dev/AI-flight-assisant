package com.example.springtuipiao.service;

import com.example.springtuipiao.pojo.BookingDetails;
import com.example.springtuipiao.pojo.BookingDetailsRequest;
import com.example.springtuipiao.pojo.CancelBookingRequest;
import com.example.springtuipiao.pojo.ChangeBookingDatesRequest;
import com.example.springtuipiao.pojo.MealRequest;
import com.example.springtuipiao.pojo.MealRequestResponse;
import com.example.springtuipiao.pojo.SpecialMeal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
public class BookingTools {

	private static final Logger logger = LoggerFactory.getLogger(BookingTools.class);

	@Autowired
	private FlightBookingService flightBookingService;

	@Autowired
	private MealService mealService;

	@Tool(description = "获取机票预定详细信息")
	public BookingDetails getBookingDetails(BookingDetailsRequest bookingDetailsRequest) {
		BookingDetails bookingDetails = flightBookingService.getBookingDetails(bookingDetailsRequest.getBookingNumber(), bookingDetailsRequest.getName());
		return bookingDetails;
	}

	@Tool(description = "修改机票预定日期")
	public String changeBooking(ChangeBookingDatesRequest request) {
		flightBookingService.changeBooking(request.getBookingNumber(), request.getName(), request.getDate(), request.getFrom(),
				request.getTo());
		return "";
	}

	@Tool(description = "取消机票预定")
	public String cancelBooking(CancelBookingRequest request) {
		flightBookingService.cancelBooking(request.getBookingNumber(), request.getName());
		return "";
	}

	@Tool(description = "查询特定预订号的餐食申请状态")
	public String queryMealStatus(String bookingNumber) {
		try {
			logger.info("查询餐食状态 - 预订号: {}", bookingNumber);

			// 调用真实的 MealService 查询餐食状态
			MealRequestResponse response = mealService.getMealRequest(bookingNumber);

			if (response.isSuccess() && response.getMealRequest() != null) {
				MealRequest mealRequest = response.getMealRequest();
				String passengerName = mealRequest.getPassengerName() != null ?
						mealRequest.getPassengerName() : "未知乘客";

				String result = String.format("✅ 预订号 %s 的餐食申请详情：\n" +
								"👤 乘客姓名：%s\n" +
								"🍽️ 餐食类型：%s\n" +
								"📊 申请状态：%s\n" +
								"⏰ 申请时间：%s",
						bookingNumber,
						passengerName,
						mealRequest.getMealType().getChineseName(),
						mealRequest.getStatus(),
						mealRequest.getRequestTime());

				logger.info("查询到餐食申请: {}", result);
				return result;
			} else {
				String result = "ℹ️ 预订号 " + bookingNumber + " 暂无特殊餐食申请";
				logger.info("未查询到餐食申请: {}", result);
				return result;
			}
		} catch (Exception e) {
			logger.error("查询餐食状态失败: {}", e.getMessage());
			return "❌ 抱歉，查询餐食状态时出现错误，请稍后重试或联系客服。";
		}
	}

	@Tool(description = "申请特殊餐食服务")
	public String applySpecialMeal(String bookingNumber, String mealType) {
		try {
			logger.info("申请特殊餐食 - 预订号: {}, 餐食类型: {}", bookingNumber, mealType);

			// 创建餐食申请请求
			MealRequest mealRequest = new MealRequest();
			mealRequest.setBookingNumber(bookingNumber);
			mealRequest.setPassengerName("系统用户");

			// 转换餐食类型字符串为枚举
			SpecialMeal specialMeal;
			try {
				specialMeal = SpecialMeal.valueOf(mealType.toUpperCase());
			} catch (IllegalArgumentException e) {
				String errorMsg = "❌ 不支持的餐食类型：" + mealType +
						"。请选择：VEGETARIAN(素食)、VEGAN(纯素)、GLUTEN_FREE(无麸质)、LOW_FAT(低脂)、MUSLIM(清真)等";
				logger.warn(errorMsg);
				return errorMsg;
			}

			mealRequest.setMealType(specialMeal);

			// 调用 MealService 申请餐食
			MealRequestResponse response = mealService.requestSpecialMeal(mealRequest);

			if (response.isSuccess()) {
				String result = String.format("✅ 特殊餐食申请成功！\n" +
								"📋 预订号：%s\n" +
								"👤 乘客：%s\n" +
								"🍽️ 餐食类型：%s\n" +
								"📊 状态：%s\n" +
								"🔢 确认号：%s",
						bookingNumber,
						mealRequest.getPassengerName(),
						mealRequest.getMealType().getChineseName(),
						mealRequest.getStatus(),
						response.getConfirmationNumber());

				logger.info("餐食申请成功: {}", result);
				return result;
			} else {
				String errorMsg = "❌ 餐食申请失败：" + response.getMessage();
				logger.warn(errorMsg);
				return errorMsg;
			}
		} catch (Exception e) {
			logger.error("申请特殊餐食失败: {}", e.getMessage());
			return "❌ 抱歉，申请特殊餐食时出现错误，请稍后重试或联系客服。";
		}
	}
}