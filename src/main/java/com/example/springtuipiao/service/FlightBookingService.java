package com.example.springtuipiao.service;

import com.example.springtuipiao.dao.BookingData;
import com.example.springtuipiao.pojo.*;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
public class FlightBookingService {

	private final BookingData db;

	public FlightBookingService() {
		db = new BookingData();
		initDemoData();
	}

	/**
	 * 随机生成5条订单放入内存存储
	 */
	private void initDemoData() {
		List<String> names = List.of("云小宝", "李千问", "张百炼", "王通义", "刘魔搭");
		List<String> airportCodes = List.of("北京", "上海", "广州", "深圳", "杭州", "南京", "青岛", "成都", "武汉", "西安", "重庆", "大连", "天津");
		Random random = new Random();

		var customers = new ArrayList<Customer>();
		var bookings = new ArrayList<Booking>();

		for (int i = 0; i < 5; i++) {
			String name = names.get(i);
			String from = airportCodes.get(random.nextInt(airportCodes.size()));
			String to = airportCodes.get(random.nextInt(airportCodes.size()));
			BookingClass bookingClass = BookingClass.values()[random.nextInt(BookingClass.values().length)];
			Customer customer = new Customer();
			customer.setName(name);

			LocalDate date = LocalDate.now().plusDays(2 * (i + 1));

			Booking booking = new Booking("10" + (i + 1), date, customer, BookingStatus.CONFIRMED, from, to, bookingClass);
			customer.getBookings().add(booking);

			customers.add(customer);
			bookings.add(booking);
		}

		// Reset the database on each start
		db.setCustomers(customers);
		db.setBookings(bookings);
	}

	public List<BookingDetails> getBookings() {
		return db.getBookings().stream().map(this::toBookingDetails).toList();
	}

	private Booking findBooking(String bookingNumber, String name) {
		return db.getBookings()
				.stream()
				.filter(b -> b.getBookingNumber().equalsIgnoreCase(bookingNumber))
				.filter(b -> b.getCustomer().getName().equalsIgnoreCase(name))
				.findFirst()
				.orElseThrow(() -> new IllegalArgumentException("Booking not found"));
	}

	public BookingDetails getBookingDetails(String bookingNumber, String name) {
		var booking = findBooking(bookingNumber, name);
		return toBookingDetails(booking);
	}

	public void changeBooking(String bookingNumber, String name, String newDate, String from, String to) {
		var booking = findBooking(bookingNumber, name);
		if (booking.getDate().isBefore(LocalDate.now().plusDays(1))) {
			throw new IllegalArgumentException("Booking cannot be changed within 24 hours of the start date.");
		}
		booking.setDate(LocalDate.parse(newDate));
		booking.setFrom(from);
		booking.setTo(to);
	}

	public void cancelBooking(String bookingNumber, String name) {
		var booking = findBooking(bookingNumber, name);
		if (booking.getDate().isBefore(LocalDate.now().plusDays(2))) {
			throw new IllegalArgumentException("Booking cannot be cancelled within 48 hours of the start date.");
		}
		booking.setBookingStatus(BookingStatus.CANCELLED);
	}

	private BookingDetails toBookingDetails(Booking booking) {
		return new BookingDetails(
				booking.getBookingNumber(),
				booking.getCustomer().getName(),
				booking.getDate(),
				booking.getBookingStatus(),
				booking.getFrom(),
				booking.getTo(),
				booking.getBookingClass().toString()
		);
	}

	/**
	 * 新增或更新客户航班预订
	 */
	public BookingDetails createOrUpdateBooking(BookingRequest request) {
		// 检查是否已存在该客户（根据身份证号或邮箱）
		Optional<BookingDetails> existingBooking = findExistingBooking(request.getIdNumber(), request.getEmail());

		if (existingBooking.isPresent()) {
			// 更新现有预订
			return updateExistingBooking(existingBooking.get(), request);
		} else {
			// 创建新预订
			return createNewBooking(request);
		}
	}

	/**
	 * 查找现有预订
	 */
	private Optional<BookingDetails> findExistingBooking(String idNumber, String email) {
		return getBookings().stream()
				.filter(booking ->
						(idNumber != null && !idNumber.trim().isEmpty() && idNumber.equals(booking.getIdNumber())) ||
								(email != null && !email.trim().isEmpty() && email.equals(booking.getEmail())))
				.findFirst();
	}

	/**
	 * 更新现有预订
	 */
	private BookingDetails updateExistingBooking(BookingDetails existing, BookingRequest request) {
		// 更新信息
		existing.setName(request.getName());
		existing.setDate(request.getDate());
		existing.setFrom(request.getFrom());
		existing.setTo(request.getTo());
		existing.setBookingClass(request.getBookingClass());
		existing.setEmail(request.getEmail());
		existing.setPhone(request.getPhone());
		existing.setIdNumber(request.getIdNumber());
		existing.setUpdateTime(LocalDateTime.now());

		System.out.println("更新客户预订: " + existing.getBookingNumber() + " - " + existing.getName());
		return existing;
	}

	/**
	 * 创建新预订
	 */
	private BookingDetails createNewBooking(BookingRequest request) {
		String bookingNumber = generateBookingNumber();

		BookingDetails newBooking = new BookingDetails();
		newBooking.setBookingNumber(bookingNumber);
		newBooking.setName(request.getName());
		newBooking.setDate(request.getDate());
		newBooking.setFrom(request.getFrom());
		newBooking.setTo(request.getTo());
		newBooking.setBookingClass(request.getBookingClass());
		newBooking.setEmail(request.getEmail());
		newBooking.setPhone(request.getPhone());
		newBooking.setIdNumber(request.getIdNumber());
		newBooking.setBookingStatus(BookingStatus.CONFIRMED);
		newBooking.setCreateTime(LocalDateTime.now());
		newBooking.setUpdateTime(LocalDateTime.now());

		// 注意：这里需要将新预订添加到实际的存储中
		// 由于您使用的是 BookingData，需要同时更新 Customer 和 Booking
		addBookingToStorage(newBooking);

		System.out.println("创建新客户预订: " + bookingNumber + " - " + request.getName());
		return newBooking;
	}

	/**
	 * 将新预订添加到存储中
	 */
	private void addBookingToStorage(BookingDetails bookingDetails) {
		// 创建 Customer
		Customer customer = new Customer();
		customer.setName(bookingDetails.getName());

		// 创建 Booking
		Booking booking = new Booking();
		booking.setBookingNumber(bookingDetails.getBookingNumber());
		booking.setDate(bookingDetails.getDate());
		booking.setCustomer(customer);
		booking.setBookingStatus(bookingDetails.getBookingStatus());
		booking.setFrom(bookingDetails.getFrom());
		booking.setTo(bookingDetails.getTo());
		booking.setBookingClass(BookingClass.valueOf(bookingDetails.getBookingClass()));

		// 添加到现有数据
		db.getCustomers().add(customer);
		db.getBookings().add(booking);
	}

	/**
	 * 生成预订编号
	 */
	private String generateBookingNumber() {
		return "FN" + System.currentTimeMillis() + new Random().nextInt(1000);
	}
}