# spring-tuipiao · AI 航班客服助手

基于 **Spring Boot 3 + Spring AI Alibaba（DashScope 通义千问）** 的航空公司智能客服系统，面向 "Funnair" 航空公司，提供机票预订管理、智能对话客服以及**特殊餐食申请服务**。

系统以 AI 大模型（`qwen-plus`）为核心，通过 Function Calling、RAG 检索与多轮记忆，实现能自主调用业务工具、具备上下文感知的聊天机器人。

---

## 技术栈

| 类别 | 技术 |
|------|------|
| 语言 | Java 21 |
| 框架 | Spring Boot 3.4.0 |
| Web | Spring MVC + WebFlux（流式响应） + Thymeleaf |
| AI | Spring AI Alibaba（DashScope 对话、Embedding、JDBC 记忆、工具调用） |
| 数据库 | MySQL（存储 AI 对话历史） |
| 构建 | Maven |
| 工具库 | Lombok、JUnit 5 |

---

## 项目结构

```
src/main/java/com/example/springtuipiao/
├── SpringTuipiaoApplication.java      # 启动类
├── config/
│   └── AiConfig.java                  # AI 装配中心（ChatClient、向量库、记忆、RAG）
├── controller/                        # 控制层（REST 接口）
│   ├── AssistantController.java       # AI 客服对话接口（流式 SSE + 餐食）
│   ├── BookingController.java         # 机票预订管理接口
│   └── MealController.java            # 特殊餐食管理接口 ★
├── service/                           # 业务层
│   ├── FlightBookingService.java      # 机票预订业务
│   ├── MealService.java               # 餐食业务（内存存储）★
│   ├── BookingTools.java              # 暴露给 AI 的工具（@Tool）★
│   └── CustomerSupportAssistant.java  # AI 客服编排（意图识别 + 调用 ChatClient）★
├── dao/
│   └── BookingData.java               # 数据访问（内存 List）
└── pojo/                              # 数据模型
    ├── SpecialMeal.java               # 餐食类型枚举（12 项）★
    ├── MealRequest.java               # 餐食申请实体 ★
    ├── MealRequestResponse.java       # 餐食申请响应 ★
    └── ...（Booking、Customer 等机票相关模型）
```

> 标注 ★ 的文件为**特殊餐食模块**相关代码。

---

## 功能模块

### 1. 机票预订管理
- 预订详情查询、日期改签、预订取消
- 新增 / 更新客户航班预订、按姓名搜索预订
- 行李政策解释（AI 对话）

### 2. AI 智能客服对话
- 流式对话接口（SSE），支持多轮上下文记忆
- 基于 RAG 的服务条款检索（`QuestionAnswerAdvisor`）
- AI 自主调用业务工具（Function Calling）

### 3. 特殊餐食服务（重点模块）★

特殊餐食模块是我负责的核心功能，允许乘客为航班预订申请特殊餐食，支持 **AI 对话申请** 与 **REST 接口申请** 两种方式。

#### 3.1 餐食类型（12 项，按四大分类）

餐食类型由 `SpecialMeal` 枚举统一定义，分为四类：

| 分类 | 餐食类型 |
|------|---------|
| 饮食类 | 素食、纯素食、无麸质、低脂、低钠 |
| 宗教类 | 清真餐、印度教餐、犹太餐 |
| 医疗类 | 糖尿病餐、清淡餐 |
| 儿童类 | 儿童餐、婴儿食品 |

#### 3.2 核心能力

- **餐食申请**：为指定预订号申请特殊餐食，生成确认号，落库（内存）
- **状态查询**：按预订号查询餐食申请状态
- **取消申请**：取消已提交的餐食申请
- **类型列表**：动态返回全部可选餐食类型（读取枚举，无硬编码）
- **AI 对话申请**：客服助手机器人可识别餐食意图，自动引导并完成申请

#### 3.3 业务规则

- 特殊餐食需在航班起飞前 **至少 24 小时** 申请
- 申请需提供**预订编号 + 乘客姓名**
- 特殊餐食**不收取额外费用**

---

## REST API 接口

### 特殊餐食接口（`/api/meals`）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/meals/request` | 申请特殊餐食 |
| GET | `/api/meals/status/{bookingNumber}` | 查询餐食申请状态 |
| DELETE | `/api/meals/cancel/{bookingNumber}` | 取消特殊餐食申请 |
| GET | `/api/meals/options` | 获取所有可选的餐食类型 |
| GET | `/api/meals/check/{bookingNumber}` | 检查预订是否有特殊餐食申请 |

### AI 客服餐食接口（`/api/assistant`）

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/api/assistant/meal/request` | 通过 AI 对话申请餐食 |
| GET | `/api/assistant/meal/status/{bookingNumber}` | 通过 AI 查询餐食状态 |

### 机票预订接口（`/api/booking`）

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/api/bookings` | 获取全部预订 |
| POST | `/api/booking/create` | 新增 / 更新预订 |
| GET | `/api/booking/{bookingNumber}` | 按预订号查询 |
| GET | `/api/booking/search` | 按姓名搜索 |
| POST | `/api/booking/quick` | 快速预订 |

---

## 餐食模块关键类说明

### `SpecialMeal`（枚举）
定义 12 种特殊餐食，每种含英文名（`englishName`）与中文展示名（`chineseName`）。业务代码与话术一律读取该枚举，不硬编码第二份清单。

### `MealService`
餐食申请的业务核心，采用内存 `ConcurrentHashMap` 存储（key = 预订号），提供：
- `requestSpecialMeal(MealRequest)`：提交申请，生成确认号
- `getMealRequest(bookingNumber)`：查询申请详情
- `cancelMealRequest(bookingNumber)`：取消申请
- `getAvailableMealOptions()`：动态返回全部分类的餐食类型

### `BookingTools`（AI 工具）
通过 `@Tool` 注解将餐食能力暴露给大模型，使 AI 对话中可自主调用：
- `queryMealStatus(bookingNumber)`：查询特定预订号的餐食申请状态
- `applySpecialMeal(bookingNumber, mealType)`：申请特殊餐食

### `CustomerSupportAssistant`（AI 客服编排）
负责餐食意图识别与处理：
- **意图识别**：关键词匹配区分「餐食申请」与「餐食查询」
- **类型识别**：`detectMealType` 从用户输入中识别具体餐食类型（素食 / 清真 / 无麸质等）
- **话术生成**：餐食申请成功、状态查询等场景的礼貌回复

---

## 快速开始

### 环境要求
- JDK 21
- Maven 3.6+
- MySQL 8.x

### 配置

编辑 `src/main/resources/application.yml`：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/chat_db?...
    username: root
    password: 你的密码
  ai:
    dashscope:
      api-key: ${AI_DASHSCOPE_API_KEY}   # 建议使用环境变量
      chat:
        options:
          model: qwen-plus
```

### 启动

```bash
mvn spring-boot:run
```

服务默认端口 **9001**。

---

## 数据说明

- **机票数据**：内存模拟，启动时随机生成 5 条演示预订，重启即重置
- **餐食数据**：内存 `ConcurrentHashMap` 存储，重启即重置
- **AI 对话历史**：MySQL `chat_db` 库持久化存储

> 餐食数据当前为内存存储，如需持久化，可引入餐食订单表并扩展 DAO 层。
