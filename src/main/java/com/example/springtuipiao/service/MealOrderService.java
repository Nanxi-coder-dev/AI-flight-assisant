package com.example.springtuipiao.service;

import com.example.springtuipiao.pojo.BookingDetails;
import com.example.springtuipiao.pojo.MealOrder;
import com.example.springtuipiao.pojo.MealOrderReply;
import com.example.springtuipiao.pojo.MealOrderState;
import com.example.springtuipiao.pojo.MealOrderStatus;
import com.example.springtuipiao.pojo.SpecialMeal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 餐食订购状态机服务
 * <p>
 * 通过对话完成餐食询问与订购，遵循 S0~S5 状态机：
 * <ul>
 *     <li>S0 空闲</li>
 *     <li>S1 询问中（已识别餐食意图，输出规则/类型列表）</li>
 *     <li>S2 待补信息（等待乘客姓名、航班编号 / 待确认下单）</li>
 *     <li>S3 待选类型（信息就绪，等待选择餐食类型）</li>
 *     <li>S4 已订餐（类型匹配成功并落库）</li>
 *     <li>S5 已取消</li>
 * </ul>
 * 会话状态按 chatId 隔离存储于内存。
 */
@Service
public class MealOrderService {

    private static final Logger log = LoggerFactory.getLogger(MealOrderService.class);

    private final FlightBookingService flightBookingService;

    private final MealService mealService;

    /** 会话状态：key = chatId */
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    public MealOrderService(FlightBookingService flightBookingService, MealService mealService) {
        this.flightBookingService = flightBookingService;
        this.mealService = mealService;
    }

    /**
     * 是否命中餐食订购相关意图（订餐/询问/取消/换餐）
     *
     * @param message 用户输入
     * @return true 表示需要由餐食订购状态机处理
     */
    public boolean isMealOrderIntent(String message) {
        return recognize(normalize(message)) != Intent.NONE;
    }

    /**
     * 是否存在进行中的餐食订购会话（非 S0 / S5）
     *
     * @param chatId 会话标识
     * @return true 表示有未完成的餐食订购流程
     */
    public boolean hasActiveSession(String chatId) {
        Session s = sessions.get(chatId == null ? "default" : chatId);
        return s != null
                && s.state != MealOrderState.S0_IDLE
                && s.state != MealOrderState.S5_CANCELLED;
    }

    /**
     * 处理一轮餐食订购对话
     *
     * @param chatId        会话标识
     * @param message       用户输入
     * @param contextBookingNumber 上下文中已存在的预订号（可为空）
     * @param contextPassengerName 上下文中已存在的乘客姓名（可为空）
     * @return 对话回复（含话术、状态与最新订单/航班信息）
     */
    public MealOrderReply handle(String chatId, String message, String contextBookingNumber, String contextPassengerName) {
        Session s = sessions.computeIfAbsent(chatId == null ? "default" : chatId, k -> new Session());
        String msg = normalize(message);

        try {
            Intent intent = recognize(msg);

            // 1. 否定/取消：优先级最高
            if (intent == Intent.CANCEL) {
                return handleCancel(s);
            }

            // 2. 修改/换餐：视为再次订餐（覆盖更新）
            if (intent == Intent.CHANGE) {
                return startOrConfirmOrder(s, msg, contextBookingNumber, contextPassengerName, true);
            }

            // 3. 确认订购
            if (intent == Intent.ORDER) {
                // 处于"待确认"状态时，再次收到订购意图视为确认
                if (s.awaitingConfirm) {
                    s.awaitingConfirm = false;
                    s.state = MealOrderState.S3_WAITING_TYPE;
                    return typeListReply(s, true);
                }
                // 已在等待选择类型，重复下单时重新给出类型列表
                if (s.state == MealOrderState.S3_WAITING_TYPE) {
                    return typeListReply(s, true);
                }
                return startOrConfirmOrder(s, msg, contextBookingNumber, contextPassengerName, false);
            }

            // 4. 询问餐食
            if (intent == Intent.ASK) {
                // 已在 S3/S4，反问规则时重新输出类型列表，停留当前状态
                if (s.state == MealOrderState.S3_WAITING_TYPE || s.state == MealOrderState.S4_ORDERED) {
                    return typeListReply(s, true);
                }
                s.state = MealOrderState.S1_INQUIRY;
                return reply(MealOrderState.S1_INQUIRY, true, RULE_TEXT, null, null);
            }

            // 5. 未命中明确意图：按当前状态处理（补信息 / 选类型 / 确认）
            return handleByState(s, msg, contextBookingNumber, contextPassengerName);
        } catch (Exception e) {
            log.error("餐食订购处理异常, chatId={}, message={}", chatId, message, e);
            return reply(s.state, false, "服务暂时繁忙，请稍后重试。", null, null);
        }
    }

    /**
     * 处理"确认订购 / 换餐"意图
     */
    private MealOrderReply startOrConfirmOrder(Session s, String msg, String ctxBooking, String ctxName, boolean isChange) {
        // 已有信息（会话或上下文）
        String existingBooking = firstNonBlank(s.bookingNumber, ctxBooking);
        String existingName = firstNonBlank(s.passengerName, ctxName);

        // 场景一：已存在完整乘客信息
        if (existingBooking != null && existingName != null) {
            if (!validName(existingName)) {
                s.state = MealOrderState.S2_WAITING_INFO;
                return reply(MealOrderState.S2_WAITING_INFO, false, "乘客姓名需为 2~20 个字符，麻烦再核对一下哦。", null, null);
            }
            if (!matchesBooking(existingBooking, existingName)) {
                s.state = MealOrderState.S2_WAITING_INFO;
                return reply(MealOrderState.S2_WAITING_INFO, false, "信息有误，请核对乘客姓名和航班编号后重新提供。", null, null);
            }

            // 已有有效订单 → 再次订餐：提示当前已订类型
            MealOrder existingOrder = mealService.getMealOrder(existingBooking);
            if (existingOrder != null && existingOrder.getStatus() == MealOrderStatus.ORDERED) {
                s.bookingNumber = existingBooking;
                s.passengerName = existingName;
                s.state = MealOrderState.S4_ORDERED;
                String text = String.format("您当前已订 %s。如需更换，请直接告诉我新的餐食类型；如需取消，请回复取消。",
                        existingOrder.getMealType().getChineseName());
                return reply(MealOrderState.S4_ORDERED, true, text, existingOrder, findBooking(existingBooking));
            }

            // 信息有效且未订餐 → 待用户确认下单
            s.bookingNumber = existingBooking;
            s.passengerName = existingName;
            s.state = MealOrderState.S2_WAITING_INFO;
            s.awaitingConfirm = true;
            String text = String.format("查到您当前的乘客信息是：%s，航班 %s。请问现在需要为您订购餐食吗？",
                    existingName, existingBooking);
            return reply(MealOrderState.S2_WAITING_INFO, true, text, null, findBooking(existingBooking));
        }

        // 场景二：无已有信息，尝试从本次输入中提取
        String name = extractName(msg);
        String booking = extractBookingNumber(msg);

        if (name != null && booking != null) {
            if (!validName(name)) {
                s.state = MealOrderState.S2_WAITING_INFO;
                return reply(MealOrderState.S2_WAITING_INFO, false, "乘客姓名需为 2~20 个字符，麻烦再核对一下哦。", null, null);
            }
            if (!matchesBooking(booking, name)) {
                s.state = MealOrderState.S2_WAITING_INFO;
                return reply(MealOrderState.S2_WAITING_INFO, false, "信息有误，请核对乘客姓名和航班编号后重新提供。", null, null);
            }
            // 一条消息内已包含下单意图 + 完整信息，直接进入选类型
            s.bookingNumber = booking;
            s.passengerName = name;
            s.state = MealOrderState.S3_WAITING_TYPE;
            return typeListReply(s, true);
        }

        // 场景三：信息不完整 → 索要姓名与航班编号
        s.state = MealOrderState.S2_WAITING_INFO;
        s.awaitingConfirm = false;
        return reply(MealOrderState.S2_WAITING_INFO, true, S2_ASK_INFO_TEXT, null, null);
    }

    /**
     * 未命中明确意图时，按当前状态处理
     */
    private MealOrderReply handleByState(Session s, String msg, String ctxBooking, String ctxName) {
        // 补充上下文信息
        if (s.bookingNumber == null && ctxBooking != null) {
            s.bookingNumber = ctxBooking;
        }
        if (s.passengerName == null && ctxName != null) {
            s.passengerName = ctxName;
        }

        // 处于"待确认下单"状态
        if (s.awaitingConfirm) {
            if (isAffirm(msg)) {
                s.awaitingConfirm = false;
                s.state = MealOrderState.S3_WAITING_TYPE;
                return typeListReply(s, true);
            }
            SpecialMeal directType = matchMealType(msg);
            if (directType != null) {
                // 直接给出类型，视为确认并订购
                s.awaitingConfirm = false;
                return orderMeal(s, directType);
            }
            // 其他输入：重复确认话术
            String text = String.format("查到您当前的乘客信息是：%s，航班 %s。请问现在需要为您订购餐食吗？",
                    s.passengerName, s.bookingNumber);
            return reply(MealOrderState.S2_WAITING_INFO, true, text, null, findBooking(s.bookingNumber));
        }

        switch (s.state) {
            case S2_WAITING_INFO:
                return handleS2(s, msg);
            case S3_WAITING_TYPE:
                return handleS3(s, msg);
            case S4_ORDERED:
                return handleS4(s, msg);
            default:
                // S0 / S1 / S5 等：未明确意图，输出规则引导
                s.state = MealOrderState.S1_INQUIRY;
                return reply(MealOrderState.S1_INQUIRY, true, RULE_TEXT, null, null);
        }
    }

    /**
     * S2 待补信息：等待姓名+航班编号，兼容跳步收到餐食类型
     */
    private MealOrderReply handleS2(Session s, String msg) {
        // 跳步容错：S2 阶段收到餐食类型，暂存后提示先补信息
        SpecialMeal jumpType = matchMealType(msg);
        if (jumpType != null) {
            s.pendingType = jumpType;
            String text = String.format("请先提供乘客姓名和航班编号哦。您想选的「%s」我已记住，等您补齐信息后直接为您安排。",
                    jumpType.getChineseName());
            return reply(MealOrderState.S2_WAITING_INFO, true, text, null, null);
        }

        String name = firstNonBlank(extractName(msg), s.passengerName);
        String booking = firstNonBlank(extractBookingNumber(msg), s.bookingNumber);

        if (name == null || booking == null) {
            return reply(MealOrderState.S2_WAITING_INFO, true, S2_ASK_INFO_TEXT, null, null);
        }
        if (!validName(name)) {
            return reply(MealOrderState.S2_WAITING_INFO, false, "乘客姓名需为 2~20 个字符，麻烦再核对一下哦。", null, null);
        }
        if (!matchesBooking(booking, name)) {
            return reply(MealOrderState.S2_WAITING_INFO, false, "信息有误，请核对乘客姓名和航班编号后重新提供。", null, null);
        }

        s.bookingNumber = booking;
        s.passengerName = name;

        // 若之前暂存了类型，直接订购
        if (s.pendingType != null) {
            SpecialMeal t = s.pendingType;
            s.pendingType = null;
            return orderMeal(s, t);
        }

        s.state = MealOrderState.S3_WAITING_TYPE;
        return typeListReply(s, true);
    }

    /**
     * S3 待选类型：匹配餐食类型并落库
     */
    private MealOrderReply handleS3(Session s, String msg) {
        SpecialMeal mealType = matchMealType(msg);
        if (mealType == null) {
            return illegalTypeReply(s, msg);
        }
        return orderMeal(s, mealType);
    }

    /**
     * S4 已订餐：允许更换类型（覆盖更新）或给出非法提示
     */
    private MealOrderReply handleS4(Session s, String msg) {
        SpecialMeal mealType = matchMealType(msg);
        if (mealType == null) {
            // 非法类型：提示暂不提供，转入 S3 等待正确类型
            s.state = MealOrderState.S3_WAITING_TYPE;
            return illegalTypeReply(s, msg);
        }
        return overwriteMeal(s, mealType);
    }

    /**
     * 处理否定/取消
     */
    private MealOrderReply handleCancel(Session s) {
        if (s.bookingNumber != null) {
            MealOrder cancelled = mealService.cancelMealOrder(s.bookingNumber);
            log.info("取消餐食订单, bookingNumber={}, exists={}", s.bookingNumber, cancelled != null);
        }
        s.state = MealOrderState.S5_CANCELLED;
        s.awaitingConfirm = false;
        s.pendingType = null;
        return reply(MealOrderState.S5_CANCELLED, true, CANCEL_TEXT, null, null);
    }

    /**
     * 落库：新增或覆盖餐食订单
     */
    private MealOrderReply orderMeal(Session s, SpecialMeal mealType) {
        MealOrder order = new MealOrder();
        order.setBookingNumber(s.bookingNumber);
        order.setPassengerName(s.passengerName);
        order.setMealType(mealType);
        order.setStatus(MealOrderStatus.ORDERED);
        order.setOrderTime(LocalDateTime.now());
        mealService.saveMealOrder(order);

        s.state = MealOrderState.S4_ORDERED;
        log.info("订餐成功, bookingNumber={}, mealType={}", s.bookingNumber, mealType.name());

        String text = String.format("已为 %s（航班 %s）订购 %s，订餐成功。您的最新航班与餐食状态已更新，后续如需调整或取消，随时告诉我。",
                s.passengerName, s.bookingNumber, mealType.getChineseName());
        return reply(MealOrderState.S4_ORDERED, true, text, order, findBooking(s.bookingNumber));
    }

    /**
     * 覆盖更新已有订单
     */
    private MealOrderReply overwriteMeal(Session s, SpecialMeal mealType) {
        MealOrder order = mealService.getMealOrder(s.bookingNumber);
        if (order == null) {
            order = new MealOrder();
            order.setBookingNumber(s.bookingNumber);
            order.setPassengerName(s.passengerName);
        }
        order.setMealType(mealType);
        order.setStatus(MealOrderStatus.ORDERED);
        order.setOrderTime(LocalDateTime.now());
        mealService.saveMealOrder(order);

        s.state = MealOrderState.S4_ORDERED;
        log.info("更新餐食订单, bookingNumber={}, mealType={}", s.bookingNumber, mealType.name());

        String text = String.format("已为您将餐食更新为 %s，订餐成功。您的最新航班与餐食状态已更新，后续如需调整或取消，随时告诉我。",
                mealType.getChineseName());
        return reply(MealOrderState.S4_ORDERED, true, text, order, findBooking(s.bookingNumber));
    }

    /**
     * 非法类型提示
     */
    private MealOrderReply illegalTypeReply(Session s, String userInput) {
        String text = String.format("抱歉，%s 目前暂不提供。请从可选餐食规格中选择一种哦。", userInput);
        return reply(MealOrderState.S3_WAITING_TYPE, false, text, null, findBooking(s.bookingNumber));
    }

    /**
     * 类型列表话术（按分类列出，读取 SpecialMeal 枚举）
     */
    private MealOrderReply typeListReply(Session s, boolean success) {
        return reply(s.state, success, buildTypeList(), null, findBooking(s.bookingNumber));
    }

    /**
     * 构建类型列表文本：读取枚举并按分类分组，不硬编码第二份清单
     */
    private String buildTypeList() {
        List<Map<String, String>> options = mealService.getAvailableMealOptions();
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (Map<String, String> o : options) {
            String category = o.getOrDefault("category", "其他");
            grouped.computeIfAbsent(category, k -> new ArrayList<>()).add(o.get("chineseName"));
        }

        StringBuilder sb = new StringBuilder("目前可选的餐食有：\n");
        for (Map.Entry<String, List<String>> e : grouped.entrySet()) {
            sb.append("· ").append(e.getKey()).append("：").append(String.join("、", e.getValue())).append("\n");
        }
        sb.append("您想选择哪一种呢？");
        return sb.toString();
    }

    /**
     * 匹配餐食类型：以枚举中文展示名为准，支持精确、包含、唯一前缀匹配
     */
    private SpecialMeal matchMealType(String msg) {
        if (msg == null || msg.isBlank()) {
            return null;
        }
        String m = msg.trim();

        // 1. 精确匹配中文展示名 / 英文名
        for (SpecialMeal meal : SpecialMeal.values()) {
            if (meal.getChineseName().equals(m) || meal.getEnglishName().equalsIgnoreCase(m)) {
                return meal;
            }
        }

        // 2. 包含匹配：用户输入包含中文展示名，取最长展示名（避免"素食"误配"纯素食"）
        SpecialMeal best = null;
        for (SpecialMeal meal : SpecialMeal.values()) {
            if (m.contains(meal.getChineseName())) {
                if (best == null || meal.getChineseName().length() > best.getChineseName().length()) {
                    best = meal;
                }
            }
        }
        if (best != null) {
            return best;
        }

        // 3. 唯一前缀匹配：中文展示名包含用户输入且唯一
        List<SpecialMeal> candidates = new ArrayList<>();
        for (SpecialMeal meal : SpecialMeal.values()) {
            if (meal.getChineseName().contains(m)) {
                candidates.add(meal);
            }
        }
        return candidates.size() == 1 ? candidates.get(0) : null;
    }

    /**
     * 意图识别（优先级从高到低，否定词优先）
     */
    private Intent recognize(String msg) {
        if (msg.isEmpty()) {
            return Intent.NONE;
        }
        if (containsAny(msg, "算了", "不用", "不订", "不要了", "先不要了", "改天", "取消订餐")) {
            return Intent.CANCEL;
        }
        if (containsAny(msg, "换一份", "换一种", "改成", "不要这个")) {
            return Intent.CHANGE;
        }
        if (containsAny(msg, "订餐", "订购", "订一份", "帮我订", "提供一份", "来一份")) {
            return Intent.ORDER;
        }
        if (containsAny(msg, "有什么餐食", "餐食规则", "菜单", "餐食类型", "有哪些吃的")) {
            return Intent.ASK;
        }
        return Intent.NONE;
    }

    /**
     * 确认类词判定（用于"待确认下单"场景）
     */
    private boolean isAffirm(String msg) {
        if (msg == null || msg.isBlank()) {
            return false;
        }
        String m = msg.trim();
        return containsAny(m, "确认", "是的", "好的", "可以", "行", "要", "嗯", "对", "ok", "OK", "Ok", "yes", "YES", "Yes", "好");
    }

    /**
     * 从输入中提取乘客姓名：优先匹配已存在的乘客姓名，再回退提取中文片段
     */
    private String extractName(String msg) {
        if (msg == null || msg.isBlank()) {
            return null;
        }
        Set<String> knownNames = flightBookingService.getBookings().stream()
                .map(BookingDetails::getName)
                .filter(n -> n != null && !n.isBlank())
                .collect(Collectors.toSet());
        for (String known : knownNames) {
            if (msg.contains(known)) {
                return known;
            }
        }
        Matcher m = Pattern.compile("[\\u4e00-\\u9fa5]{2,20}").matcher(msg);
        return m.find() ? m.group() : null;
    }

    /**
     * 从输入中提取预订号：匹配已存在的预订号
     */
    private String extractBookingNumber(String msg) {
        if (msg == null || msg.isBlank()) {
            return null;
        }
        Set<String> known = flightBookingService.getBookings().stream()
                .map(BookingDetails::getBookingNumber)
                .filter(n -> n != null && !n.isBlank())
                .collect(Collectors.toSet());
        Matcher m = Pattern.compile("[A-Za-z0-9]+").matcher(msg);
        while (m.find()) {
            if (known.contains(m.group())) {
                return m.group();
            }
        }
        return null;
    }

    /**
     * 校验乘客姓名：非空且 2~20 字符
     */
    private boolean validName(String name) {
        return name != null && name.trim().length() >= 2 && name.trim().length() <= 20;
    }

    /**
     * 校验乘客与航班是否匹配
     */
    private boolean matchesBooking(String bookingNumber, String name) {
        return flightBookingService.getBookings().stream()
                .anyMatch(b -> b.getBookingNumber().equals(bookingNumber) && b.getName().equals(name));
    }

    /**
     * 根据预订号查找航班信息
     */
    private BookingDetails findBooking(String bookingNumber) {
        if (bookingNumber == null) {
            return null;
        }
        return flightBookingService.getBookings().stream()
                .filter(b -> b.getBookingNumber().equals(bookingNumber))
                .findFirst()
                .orElse(null);
    }

    private boolean containsAny(String text, String... keywords) {
        for (String kw : keywords) {
            if (text.contains(kw)) {
                return true;
            }
        }
        return false;
    }

    private String normalize(String message) {
        return message == null ? "" : message.trim();
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) {
                return v.trim();
            }
        }
        return null;
    }

    private MealOrderReply reply(MealOrderState state, boolean success, String text, MealOrder order, BookingDetails booking) {
        return new MealOrderReply(state, success, text, order, booking);
    }

    /**
     * 会话上下文
     */
    private static class Session {
        MealOrderState state = MealOrderState.S0_IDLE;
        String passengerName;
        String bookingNumber;
        SpecialMeal pendingType;   // S2 跳步暂存的餐食类型
        boolean awaitingConfirm;   // 信息已就绪，等待用户确认下单
    }

    /**
     * 意图枚举
     */
    private enum Intent {
        NONE, CANCEL, CHANGE, ORDER, ASK
    }

    // ===================== 话术模板 =====================

    /** 询问规则 */
    private static final String RULE_TEXT =
            "您好，我们支持多种特殊餐食，涵盖饮食、宗教、医疗以及儿童婴儿类。如果您需要订购，可以告诉我乘客姓名和航班编号，我来帮您安排。";

    /** 索要信息 */
    private static final String S2_ASK_INFO_TEXT =
            "您好，我们支持多种特殊餐食，涵盖饮食、宗教、医疗以及儿童婴儿类。为了帮您订餐，麻烦提供一下乘客姓名和航班编号哦。";

    /** 取消成功 */
    private static final String CANCEL_TEXT =
            "好的，已为您取消本次订餐，本次服务就到这里。如果之后需要订餐，随时找我就可以。";
}
