package com.example.springtuipiao.controller;

import com.example.springtuipiao.pojo.BookingDetails;
import com.example.springtuipiao.pojo.MealOrderReply;
import com.example.springtuipiao.service.CustomerSupportAssistant;
import com.example.springtuipiao.service.FlightBookingService;
import com.example.springtuipiao.service.MealOrderService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import com.example.springtuipiao.pojo.BookingRequest;

import java.time.LocalDate;
import java.util.Map;
import java.util.HashMap;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

@RequestMapping("/api/assistant")
@RestController
@CrossOrigin("*")
public class AssistantController {

	private final CustomerSupportAssistant agent;

	@Autowired
	private FlightBookingService flightBookingService;

	@Autowired
	private MealOrderService mealOrderService;

	public AssistantController(CustomerSupportAssistant agent) {
		this.agent = agent;
	}

	/**
	 * 流式聊天接口（支持餐食功能）
	 */
	@RequestMapping(path="/chat", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	public Flux<String> chat(@RequestParam(name = "chatId") String chatId,
							 @RequestParam(name = "userMessage") String userMessage,
							 @RequestParam(name = "bookingNumber", required = false) String bookingNumber,
							 @RequestParam(name = "passengerName", required = false) String passengerName) {

		// 对于所有请求，都传递给AI处理，但提供预订信息用于餐食功能
		String finalBookingNumber = extractAndValidateBookingNumber(userMessage, bookingNumber);
		String finalPassengerName = extractAndValidatePassengerName(userMessage, passengerName, finalBookingNumber);

		System.out.println("处理请求 - 消息: " + userMessage + ", 预订号: " + finalBookingNumber + ", 乘客: " + finalPassengerName);

		return agent.chat(chatId, userMessage, finalBookingNumber, finalPassengerName);
	}

	/**
	 * 提取并验证预订号（查询数据库）
	 */
	private String extractAndValidateBookingNumber(String userMessage, String existingBookingNumber) {
		// 如果已经有预订号，验证是否存在
		if (existingBookingNumber != null && !existingBookingNumber.trim().isEmpty()) {
			if (isValidBooking(existingBookingNumber)) {
				return existingBookingNumber;
			}
		}

		// 从消息中提取数字作为预订号，并验证是否存在
		if (userMessage != null) {
			Pattern pattern = Pattern.compile("\\d+");
			Matcher matcher = pattern.matcher(userMessage);
			while (matcher.find()) {
				String foundNumber = matcher.group();
				if (isValidBooking(foundNumber)) {
					return foundNumber;
				}
			}
		}

		return null;
	}

	/**
	 * 提取并验证乘客姓名（查询数据库）
	 */
	private String extractAndValidatePassengerName(String userMessage, String existingPassengerName, String bookingNumber) {
		// 如果有预订号，从数据库获取真实姓名
		if (bookingNumber != null && isValidBooking(bookingNumber)) {
			String realName = getPassengerName(bookingNumber);
			if (realName != null) {
				// 验证提供的姓名是否匹配
				if (existingPassengerName != null && !existingPassengerName.trim().isEmpty()) {
					if (realName.equals(existingPassengerName)) {
						return existingPassengerName;
					} else {
						// 姓名不匹配，使用数据库中的真实姓名
						return realName;
					}
				}
				return realName;
			}
		}

		// 如果没有预订号，使用提供的姓名
		if (existingPassengerName != null && !existingPassengerName.trim().isEmpty()) {
			return existingPassengerName;
		}

		// 从消息中提取中文姓名
		if (userMessage != null) {
			Pattern pattern = Pattern.compile("[\\u4e00-\\u9fa5]{2,4}");
			Matcher matcher = pattern.matcher(userMessage);
			if (matcher.find()) {
				return matcher.group();
			}
		}

		return null;
	}

	/**
	 * 验证预订是否存在
	 */
	private boolean isValidBooking(String bookingNumber) {
		try {
			// 通过获取所有预订来验证
			return flightBookingService.getBookings().stream()
					.anyMatch(booking -> booking.getBookingNumber().equals(bookingNumber));
		} catch (Exception e) {
			return false;
		}
	}

	/**
	 * 获取乘客姓名
	 */
	private String getPassengerName(String bookingNumber) {
		try {
			return flightBookingService.getBookings().stream()
					.filter(booking -> booking.getBookingNumber().equals(bookingNumber))
					.map(booking -> booking.getName()) // 使用 getName() 方法
					.findFirst()
					.orElse(null);
		} catch (Exception e) {
			return null;
		}
	}

	/**
	 * 餐食订购结构化接口（供 Vue3 前端对接）
	 * <p>
	 * 返回完整状态：话术、当前状态、最新餐食订单与航班信息。
	 */
	@PostMapping("/meal-order")
	public MealOrderReply mealOrder(@RequestBody Map<String, String> request) {
		String chatId = request.get("chatId");
		String message = request.get("message");
		String bookingNumber = request.get("bookingNumber");
		String passengerName = request.get("passengerName");
		return mealOrderService.handle(chatId, message, bookingNumber, passengerName);
	}

	/* 专门处理餐食申请的端点
	 */
	@PostMapping("/meal/request")
	public Map<String, Object> handleMealRequest(@RequestBody Map<String, String> request) {
		String mealType = request.get("mealType");
		String bookingNumber = request.get("bookingNumber");
		String passengerName = request.get("passengerName");

		Map<String, Object> response = new HashMap<>();

		// 验证预订信息
		if (bookingNumber == null || !isValidBooking(bookingNumber)) {
			response.put("response", "❌ 预订编号无效或不存在");
			response.put("type", "ERROR");
			return response;
		}

		String userMessage = "申请" + mealType + "餐食";
		String mealResponse = agent.handleMealRequest(userMessage, bookingNumber, passengerName);

		response.put("response", mealResponse);
		response.put("type", "MEAL_REQUEST");

		return response;
	}

	/**
	 * 查询餐食申请状态
	 */
	@GetMapping("/meal/status/{bookingNumber}")
	public Map<String, Object> getMealStatus(@PathVariable String bookingNumber) {
		Map<String, Object> response = new HashMap<>();

		// 验证预订号
		if (!isValidBooking(bookingNumber)) {
			response.put("response", "❌ 预订编号无效或不存在");
			response.put("bookingNumber", bookingNumber);
			return response;
		}

		String mealResponse = agent.processMealQuery(bookingNumber);
		response.put("response", mealResponse);
		response.put("bookingNumber", bookingNumber);

		return response;
	}

	/**
	 * 非流式聊天接口（兼容原有调用）
	 */
	@PostMapping("/chat-sync")
	public Map<String, Object> handleUserMessage(@RequestBody Map<String, String> request) {
		String userMessage = request.get("message");
		String bookingNumber = request.get("bookingNumber");
		String passengerName = request.get("passengerName");

		Map<String, Object> response = new HashMap<>();

		// 验证预订信息
		if (bookingNumber != null && !isValidBooking(bookingNumber)) {
			response.put("response", "❌ 预订编号无效或不存在");
			response.put("type", "ERROR");
			return response;
		}

		String defaultResponse = agent.processUserQuery(userMessage);
		response.put("response", defaultResponse);
		response.put("type", "GENERAL");

		return response;
	}

}