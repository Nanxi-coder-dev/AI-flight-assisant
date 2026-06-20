package com.example.springtuipiao.controller;

import com.example.springtuipiao.pojo.BookingDetails;
import com.example.springtuipiao.pojo.BookingRequest;
import com.example.springtuipiao.service.FlightBookingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/")
@CrossOrigin("*") //允许所有接口进行请求
public class BookingController {

	private final FlightBookingService flightBookingService;

	@Autowired
	public BookingController(FlightBookingService flightBookingService) {
		this.flightBookingService = flightBookingService;
	}

	@RequestMapping("/")
	public String index() {
		return "index";
	}

	@RequestMapping("/api/bookings")
	@ResponseBody
	public List<BookingDetails> getBookings() {
		return flightBookingService.getBookings();
	}

	/**
	 * 新增或更新航班预订
	 */
	@PostMapping("/api/booking/create")
	@ResponseBody
	public Map<String, Object> createOrUpdateBooking(@RequestBody Map<String, String> bookingRequest) {
		Map<String, Object> response = new HashMap<>();

		try {
			// 验证必填字段
			if (!validateBookingRequest(bookingRequest, response)) {
				return response;
			}

			// 创建请求对象
			BookingRequest request = createBookingRequest(bookingRequest);

			// 调用服务创建或更新预订
			BookingDetails bookingDetails = flightBookingService.createOrUpdateBooking(request);

			response.put("success", true);
			response.put("bookingNumber", bookingDetails.getBookingNumber());
			response.put("message", "🎉 航班预订成功！");
			response.put("bookingDetails", bookingDetails);

			System.out.println("预订创建/更新成功: " + bookingDetails.getBookingNumber());

		} catch (Exception e) {
			response.put("success", false);
			response.put("message", "❌ 预订失败: " + e.getMessage());
			e.printStackTrace();
		}

		return response;
	}

	/**
	 * 根据预订号查询预订详情
	 */
	@GetMapping("/api/booking/{bookingNumber}")
	@ResponseBody
	public Map<String, Object> getBookingByNumber(@PathVariable String bookingNumber) {
		Map<String, Object> response = new HashMap<>();

		try {
			// 从所有预订中查找
			BookingDetails booking = flightBookingService.getBookings().stream()
					.filter(b -> b.getBookingNumber().equals(bookingNumber))
					.findFirst()
					.orElse(null);

			if (booking != null) {
				response.put("success", true);
				response.put("booking", booking);
			} else {
				response.put("success", false);
				response.put("message", "未找到预订编号: " + bookingNumber);
			}

		} catch (Exception e) {
			response.put("success", false);
			response.put("message", "查询失败: " + e.getMessage());
		}

		return response;
	}

	/**
	 * 根据乘客姓名搜索预订
	 */
	@GetMapping("/api/booking/search")
	@ResponseBody
	public Map<String, Object> searchBookingsByName(@RequestParam String name) {
		Map<String, Object> response = new HashMap<>();

		try {
			List<BookingDetails> bookings = flightBookingService.getBookings().stream()
					.filter(b -> b.getName().contains(name))
					.toList();

			response.put("success", true);
			response.put("bookings", bookings);
			response.put("count", bookings.size());

		} catch (Exception e) {
			response.put("success", false);
			response.put("message", "搜索失败: " + e.getMessage());
		}

		return response;
	}

	/**
	 * 快速预订接口（简化参数）
	 */
	@PostMapping("/api/booking/quick")
	@ResponseBody
	public Map<String, Object> quickBooking(@RequestBody Map<String, String> quickRequest) {
		Map<String, Object> response = new HashMap<>();

		try {
			// 提取必要信息，设置默认值
			String name = quickRequest.get("name");
			String date = quickRequest.get("date") != null ? quickRequest.get("date") : LocalDate.now().plusDays(7).toString();
			String from = quickRequest.get("from");
			String to = quickRequest.get("to");
			String bookingClass = quickRequest.get("bookingClass") != null ? quickRequest.get("bookingClass") : "经济舱";

			// 验证必要信息
			if (name == null || from == null || to == null) {
				response.put("success", false);
				response.put("message", "❌ 缺少必要信息：姓名、出发地、目的地");
				return response;
			}

			// 创建预订请求
			BookingRequest request = new BookingRequest();
			request.setName(name);
			request.setDate(LocalDate.parse(date));
			request.setFrom(from);
			request.setTo(to);
			request.setBookingClass(bookingClass);
			request.setEmail(quickRequest.get("email"));
			request.setPhone(quickRequest.get("phone"));
			request.setIdNumber(quickRequest.get("idNumber"));

			// 执行预订
			BookingDetails bookingDetails = flightBookingService.createOrUpdateBooking(request);

			response.put("success", true);
			response.put("bookingNumber", bookingDetails.getBookingNumber());
			response.put("message", "✅ 预订成功！您的预订编号：" + bookingDetails.getBookingNumber());
			response.put("bookingDetails", bookingDetails);

		} catch (Exception e) {
			response.put("success", false);
			response.put("message", "❌ 快速预订失败: " + e.getMessage());
		}

		return response;
	}

	/**
	 * 验证预订请求
	 */
	private boolean validateBookingRequest(Map<String, String> request, Map<String, Object> response) {
		String name = request.get("name");
		String date = request.get("date");
		String from = request.get("from");
		String to = request.get("to");
		String bookingClass = request.get("bookingClass");

		if (name == null || name.trim().isEmpty()) {
			response.put("success", false);
			response.put("message", "❌ 乘客姓名不能为空");
			return false;
		}

		if (date == null || date.trim().isEmpty()) {
			response.put("success", false);
			response.put("message", "❌ 航班日期不能为空");
			return false;
		}

		if (from == null || from.trim().isEmpty()) {
			response.put("success", false);
			response.put("message", "❌ 出发地不能为空");
			return false;
		}

		if (to == null || to.trim().isEmpty()) {
			response.put("success", false);
			response.put("message", "❌ 目的地不能为空");
			return false;
		}

		if (bookingClass == null || bookingClass.trim().isEmpty()) {
			response.put("success", false);
			response.put("message", "❌ 舱位等级不能为空");
			return false;
		}

		return true;
	}

	/**
	 * 创建预订请求对象
	 */
	private BookingRequest createBookingRequest(Map<String, String> request) {
		BookingRequest bookingRequest = new BookingRequest();

		bookingRequest.setName(request.get("name"));
		bookingRequest.setDate(LocalDate.parse(request.get("date")));
		bookingRequest.setFrom(request.get("from"));
		bookingRequest.setTo(request.get("to"));
		bookingRequest.setBookingClass(request.get("bookingClass"));
		bookingRequest.setEmail(request.get("email"));
		bookingRequest.setPhone(request.get("phone"));
		bookingRequest.setIdNumber(request.get("idNumber"));

		return bookingRequest;
	}

	/**
	 * 健康检查端点
	 */
	@GetMapping("/api/health")
	@ResponseBody
	public Map<String, Object> healthCheck() {
		Map<String, Object> response = new HashMap<>();
		response.put("status", "UP");
		response.put("service", "Booking Service");
		response.put("timestamp", System.currentTimeMillis());
		response.put("bookingsCount", flightBookingService.getBookings().size());
		return response;
	}
}