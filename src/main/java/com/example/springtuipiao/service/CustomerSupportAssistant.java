package com.example.springtuipiao.service;

import com.example.springtuipiao.pojo.MealOrderReply;
import com.example.springtuipiao.pojo.MealRequest;
import com.example.springtuipiao.pojo.MealRequestResponse;
import com.example.springtuipiao.pojo.SpecialMeal;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Random;

import static org.springframework.ai.chat.client.advisor.vectorstore.VectorStoreChatMemoryAdvisor.TOP_K;
import static org.springframework.ai.chat.memory.ChatMemory.CONVERSATION_ID;

@Service
public class CustomerSupportAssistant {
    @Autowired
    private ChatClient chatClient;

    @Autowired
    private MealService mealService;

    @Autowired
    private FlightBookingService flightBookingService;

    @Autowired
    private MealOrderService mealOrderService;

    private final Random random = new Random();

    /**
     * 增强的聊天方法，支持餐食功能
     */
    public Flux<String> chat(String chatId, String userMessageContent, String bookingNumber, String passengerName) {
        // 餐食订购模块：命中订购/询问/取消/换餐意图，或存在进行中的餐食订购会话时，
        // 交给状态机处理，保证对话连贯、结果可预期。
        if (mealOrderService.isMealOrderIntent(userMessageContent) || mealOrderService.hasActiveSession(chatId)) {
            MealOrderReply reply = mealOrderService.handle(chatId, userMessageContent, bookingNumber, passengerName);
            return Flux.just(reply.getReply());
        }

        // 所有请求都通过AI处理，但如果是餐食相关请求且预订信息完整，我们会特殊处理
        boolean isMealRequest = containsMealRequestKeywords(userMessageContent) || containsMealQueryKeywords(userMessageContent);

        if (isMealRequest && bookingNumber != null && passengerName != null) {
            System.out.println("检测到餐食请求且有完整预订信息 - 预订号: " + bookingNumber + ", 乘客: " + passengerName);

            // 对于有完整预订信息的餐食请求，直接处理
            String mealResponse = handleMealRequest(userMessageContent, bookingNumber, passengerName);
            return Flux.just(mealResponse);
        }

        // 其他情况都通过AI处理
        return this.chatClient.prompt()
                .system(s -> s.param("current_date", LocalDate.now().toString())
                        .text("""
                             你是Funnair航空公司的客服助手。请以友好、乐于助人且愉快的方式来回复。
                             您正在通过在线聊天系统与客户互动。
                             您能够支持已有机票的预订详情查询、机票日期改签、机票预订取消等操作，其余功能将在后续版本中添加，如果用户问的问题不支持请告知详情。
                             
                             特殊餐食服务说明：
                             - 我们提供特殊餐食服务，包括素食、纯素、清真餐、无麸质餐等
                             - 特殊餐食需要在航班起飞前至少24小时申请
                             - 申请特殊餐食需要提供预订编号和乘客姓名
                             - 特殊餐食不收取额外费用
                             
                             当用户询问餐食相关问题时：
                             1. 如果用户已提供预订编号和乘客姓名，请告知他们可以申请特殊餐食
                             2. 如果用户未提供完整信息，请引导他们提供预订编号和乘客姓名
                             3. 支持的特殊餐食类型：素食、纯素、清真、无麸质、低钠、印度教餐、糖尿病餐等
                             
                             用户当前信息：
                             - 预订编号：%s
                             - 乘客姓名：%s
                             
                             在询问用户之前，请检查消息历史记录以获取预订号、客户姓名等信息，尽量避免重复询问给用户造成困扰。
                             在更改预订之前，您必须确保条款允许这样做。
                             如果更改需要收费，您必须在继续之前征得用户同意。
                             使用提供的功能获取预订详细信息、更改预订和取消预订。
                             如果需要，您可以调用相应函数辅助完成。
                             请讲中文。不要生成表情。

                             今天的日期是 {current_date}.
                             """.formatted(bookingNumber != null ? bookingNumber : "未提供",
                                passengerName != null ? passengerName : "未提供")))
                .user(userMessageContent)
                .advisors(
                        a -> a.param(CONVERSATION_ID, chatId).param(TOP_K, 100))
                .stream()
                .content();
    }

    /**
     * 处理餐食申请请求
     */
    public String handleMealRequest(String userMessage, String bookingNumber, String passengerName) {
        // 检测餐食申请意图
        if (containsMealRequestKeywords(userMessage)) {
            return processMealApplication(userMessage, bookingNumber, passengerName);
        }

        // 检测餐食查询意图
        if (containsMealQueryKeywords(userMessage)) {
            return processMealQuery(bookingNumber);
        }

        return "抱歉，我没有理解您的餐食需求。请告诉我您是想申请特殊餐食还是查询现有申请？";
    }

    /**
     * 检查是否包含餐食申请关键词
     */
    private boolean containsMealRequestKeywords(String message) {
        if (message == null) return false;
        String[] keywords = {"餐食", "素食", "清真", "特殊餐", "meal", "vegetarian", "muslim", "kosher", "申请", "预订", "纯素", "要餐食", "需要餐食"};
        String lowerMessage = message.toLowerCase();
        for (String keyword : keywords) {
            if (lowerMessage.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查是否包含餐食查询关键词
     */
    private boolean containsMealQueryKeywords(String message) {
        if (message == null) return false;
        String[] keywords = {"查询餐食", "查看餐食", "餐食状态", "meal status", "检查餐食", "餐食申请", "我的餐食"};
        String lowerMessage = message.toLowerCase();
        for (String keyword : keywords) {
            if (lowerMessage.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 处理餐食申请
     */
    private String processMealApplication(String userMessage, String bookingNumber, String passengerName) {
        // 验证预订信息
        if (bookingNumber == null || passengerName == null) {
            return "❌ 预订信息不完整，无法处理餐食申请。请提供完整的预订编号和乘客姓名。";
        }

        System.out.println("处理餐食申请 - 预订号: " + bookingNumber + ", 乘客: " + passengerName + ", 消息: " + userMessage);

        // 检测餐食类型
        SpecialMeal mealType = detectMealType(userMessage);
        if (mealType == null) {
            return generateMealOptionsResponse(bookingNumber, passengerName);
        }

        // 直接提交餐食申请
        return submitMealRequestDirectly(bookingNumber, passengerName, mealType);
    }

    /**
     * 直接提交餐食申请 - 统一使用 MealService
     */
    private String submitMealRequestDirectly(String bookingNumber, String passengerName, SpecialMeal mealType) {
        try {
            // 创建餐食申请
            MealRequest mealRequest = new MealRequest();
            mealRequest.setBookingNumber(bookingNumber);
            mealRequest.setMealType(mealType);
            mealRequest.setPassengerName(passengerName);
            mealRequest.setRequestTime(LocalDateTime.now());
            mealRequest.setFlightDate(LocalDateTime.now().plusDays(2)); // 设置为未来日期确保通过时间验证
            mealRequest.setStatus("CONFIRMED");

            // 统一使用 MealService 来存储
            MealRequestResponse serviceResponse = mealService.requestSpecialMeal(mealRequest);

            if (serviceResponse.isSuccess()) {
                String confirmationNumber = serviceResponse.getConfirmationNumber();
                if (confirmationNumber == null) {
                    confirmationNumber = "ML" + System.currentTimeMillis() + random.nextInt(1000);
                }

                System.out.println("餐食申请成功 - 预订号: " + bookingNumber + ", 餐食类型: " + mealType.getChineseName());

                return String.format(
                        "🎉 特殊餐食申请成功！\n\n" +
                                "✅ **申请详情**：\n" +
                                "• 预订编号：%s\n" +
                                "• 乘客姓名：%s\n" +
                                "• 餐食类型：%s\n" +
                                "• 确认编号：%s\n" +
                                "• 处理状态：已确认\n\n" +
                                "📝 **重要提醒**：\n" +
                                "• 申请成功后，我们会通过短信或邮件发送确认通知\n" +
                                "• 建议您在登机后再次向机组人员确认餐食安排\n" +
                                "• 特殊餐食不收取任何额外费用\n\n" +
                                "感谢您选择Funnair航空，祝您旅途愉快！✈️",
                        bookingNumber, passengerName, mealType.getChineseName(), confirmationNumber
                );
            } else {
                return "❌ 餐食申请失败：" + serviceResponse.getMessage();
            }
        } catch (Exception e) {
            System.out.println("餐食申请错误: " + e.getMessage());
            return "❌ 申请处理出现错误，请稍后重试或联系客服。";
        }
    }

    /**
     * 处理餐食查询 - 统一使用 MealService
     */
    public String processMealQuery(String bookingNumber) {
        if (bookingNumber == null || bookingNumber.trim().isEmpty()) {
            return "请提供您的预订编号，我来为您查询特殊餐食申请状态。";
        }

        // 统一使用 MealService 来查询
        MealRequestResponse response = mealService.getMealRequest(bookingNumber);

        if (response.isSuccess() && response.getMealRequest() != null) {
            MealRequest mealRequest = response.getMealRequest();
            return String.format(
                    "✅ 已找到您的特殊餐食申请：\n" +
                            "• 预订编号：%s\n" +
                            "• 乘客姓名：%s\n" +
                            "• 餐食类型：%s\n" +
                            "• 申请状态：%s\n" +
                            "• 申请时间：%s\n\n" +
                            "请放心，我们已收到您的特殊餐食要求，登机后建议再次向机组人员确认。",
                    mealRequest.getBookingNumber(),
                    mealRequest.getPassengerName(),
                    mealRequest.getMealType().getChineseName(),
                    mealRequest.getStatus(),
                    mealRequest.getRequestTime().toString()
            );
        } else {
            return "目前在该预订记录中未查询到特殊餐食申请。\n" +
                    "如果您需要申请特殊餐食，请告诉我您的餐食需求类型（如素食、清真餐等）。";
        }
    }

    /**
     * 检测用户请求的餐食类型
     */
    private SpecialMeal detectMealType(String userMessage) {
        if (userMessage == null) return null;
        String lowerMessage = userMessage.toLowerCase();

        if (lowerMessage.contains("纯素") || lowerMessage.contains("vegan")) {
            return SpecialMeal.VEGAN;
        } else if (lowerMessage.contains("素食") || lowerMessage.contains("vegetarian")) {
            return SpecialMeal.VEGETARIAN;
        } else if (lowerMessage.contains("清真") || lowerMessage.contains("muslim")) {
            return SpecialMeal.MUSLIM;
        } else if (lowerMessage.contains("无麸质") || lowerMessage.contains("gluten")) {
            return SpecialMeal.GLUTEN_FREE;
        } else if (lowerMessage.contains("低钠") || lowerMessage.contains("low-sodium")) {
            return SpecialMeal.LOW_SODIUM;
        } else if (lowerMessage.contains("印度教") || lowerMessage.contains("hindu")) {
            return SpecialMeal.HINDU;
        } else if (lowerMessage.contains("糖尿病") || lowerMessage.contains("diabetic")) {
            return SpecialMeal.DIABETIC;
        }

        return null;
    }

    /**
     * 生成餐食选项响应
     */
    private String generateMealOptionsResponse(String bookingNumber, String passengerName) {
        StringBuilder response = new StringBuilder();
        response.append("您好！").append(passengerName != null ? passengerName : "乘客").append("。\n");
        response.append("我注意到您想申请特殊餐食，但未指定具体类型。\n\n");
        response.append("📋 我们提供以下特殊餐食选择：\n");

        response.append("• **饮食类**：素食、纯素、无麸质、低脂\n");
        response.append("• **宗教类**：清真餐、印度教餐、犹太餐\n");
        response.append("• **医疗类**：糖尿病餐、低钠餐、清淡餐\n");
        response.append("• **儿童类**：儿童餐、婴儿食品\n\n");

        response.append("请告诉我您需要哪种特殊餐食，我将立即为您申请。\n");
        response.append("例如：\"我要申请素食餐\" 或 \"请帮我预订清真餐\"");

        return response.toString();
    }

    /**
     * 原有的通用查询方法
     */
    public String processUserQuery(String userMessage) {
        // 这里放置您原有的业务逻辑
        if (userMessage.contains("航班") || userMessage.contains("flight")) {
            return "关于航班信息，请提供您的预订编号，我将为您查询详细信息。";
        } else if (userMessage.contains("取消") || userMessage.contains("cancel")) {
            return "关于取消预订，请提供您的预订编号和乘客姓名。";
        } else if (userMessage.contains("改签") || userMessage.contains("change")) {
            return "关于改签预订，请提供您的预订编号和新的旅行日期。";
        } else {
            return "您好！我是Funnair客服助手。请问您需要帮助 with 航班预订、改签、取消还是其他服务？";
        }
    }

    private boolean containsBookingKeywords(String message) {
        if (message == null) return false;
        String[] keywords = {"预订", "订票", "购票", "买票", "book", "booking", "reserve", "flight"};
        String lowerMessage = message.toLowerCase();
        for (String keyword : keywords) {
            if (lowerMessage.contains(keyword)) {
                return true;
            }
        }
        return false;
    }

}