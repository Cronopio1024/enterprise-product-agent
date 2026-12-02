# 知航企业产品知识问答 Agent

一个可在两天内跑通的单 Agent 示例项目：

- Spring Boot 4.2.0、Java 21、Maven
- Spring `RestClient` 调用 DeepSeek Chat Completions
- 本地 Markdown 产品知识检索
- 一个只读工具：按产品编码查询 MySQL 中的当前价格和可售席位
- MySQL 保存会话、消息、知识来源、工具摘要和请求日志
- Vue 3 单页聊天界面，不需要 Node 构建

> 项目内的企业和产品资料均为虚构演示内容，不代表任何真实企业的价格、库存或服务承诺。

## 页面预览

![产品知识问答聊天页](docs/images/chat-demo.png)

这个项目主要用来练习一条完整的 Agent 请求链：模型先根据整理好的产品资料回答；
遇到价格和库存时，再由模型发起工具调用，查询 MySQL 后把结果交还给模型。
目标不是堆很多 Agent，而是把一条可运行、可排错的链路写清楚。

## 安全与演示范围

这是一个学习和作品展示项目，不是可直接部署的生产系统。

- 当前没有登录鉴权、租户隔离、调用限流和完整的接口审计。
- Hibernate 自动建表仅用于本地演示，正式环境应改用数据库迁移工具。
- API Key 和数据库密码必须通过环境变量提供，不能提交到 Git。
- 页面和知识库中的企业、产品、价格及服务政策均为虚构示例。
- 如果基于本项目继续开发，上线前至少要补充身份认证、权限控制、限流、
  密钥托管、日志脱敏和自动化安全测试。

## 请求链路

```text
浏览器
  ↓ POST /api/chat
ChatController
  ↓
AgentService
  ├─ ConversationService：读取最近历史、保存用户/助手消息
  ├─ KnowledgeService：Markdown 分段与关键词检索
  ├─ PromptBuilder：生成系统约束和资料上下文
  ├─ DeepSeekClient：调用模型服务
  └─ ToolRegistry → ProductInventoryTool → ProductRepository → MySQL
       ↓ 模型请求 tool_calls
       执行工具，将 tool 结果回传模型
       ↓ 模型生成最终回答
ChatResponse
```

模型最多执行一轮工具调用。如果第二轮仍请求工具，项目会终止并返回受控错误，避免死循环。

## 环境要求

- JDK 21
- MySQL 8
- Maven 3.6.3+
- 能访问 `https://api.deepseek.com` 和前端 Vue CDN

检查 Java：

```powershell
java -version
```

本项目已在 Java `21.0.6` 和 Maven `3.9.9` 下编译测试。

部分旧 JDK 21 安装自带的 `cacerts` 可能无法验证 DeepSeek 当前证书链。项目在
Windows 上会显式使用系统根证书库 `WINDOWS-ROOT`，仍然执行完整 TLS 证书校验；
不会通过关闭证书验证来绕过错误。

## 初始化 MySQL

使用 Navicat 或任意 MySQL 客户端，以管理员账号执行：

```sql
CREATE DATABASE IF NOT EXISTS enterprise_product_agent
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'agent_app'@'localhost'
  IDENTIFIED BY '替换为你自己的密码';

ALTER USER 'agent_app'@'localhost'
  IDENTIFIED BY '替换为你自己的密码';

GRANT SELECT, INSERT, UPDATE, DELETE,
      CREATE, ALTER, DROP, INDEX, REFERENCES
ON enterprise_product_agent.* TO 'agent_app'@'localhost';

FLUSH PRIVILEGES;
```

Hibernate 在本地开发环境使用 `ddl-auto=update` 自动建表。首次启动会写入三个演示产品。

## 配置环境变量

在 IntelliJ 的 `AgentApplication` 运行配置中设置，或只在当前 PowerShell 会话中设置：

```text
DB_URL=jdbc:mysql://localhost:3306/enterprise_product_agent?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia%2FHong_Kong&characterEncoding=utf8
DB_USERNAME=agent_app
DB_PASSWORD=你的数据库密码
DEEPSEEK_API_KEY=你的 DeepSeek API Key
```

可选覆盖：

```text
DEEPSEEK_BASE_URL=https://api.deepseek.com
DEEPSEEK_MODEL=deepseek-flash
```

不要将真实密码或 API Key 写入源码、README、日志或 Git。

## 启动

在 IntelliJ 运行：

```text
com.example.productagent.EnterpriseProductAgentApplication
```

或在项目根目录执行：

```powershell
.\mvnw.cmd spring-boot:run
```

打开：

```text
http://localhost:8080
```

## API

### 发送问题

```http
POST /api/chat
Content-Type: application/json
```

首次请求：

```json
{
  "message": "知航团队版支持哪些能力？"
}
```

多轮请求时传回响应中的 `conversationId`：

```json
{
  "conversationId": "响应中的 UUID",
  "message": "那现在一年多少钱，还有多少席位？"
}
```

成功响应：

```json
{
  "conversationId": "UUID",
  "answer": "回答正文",
  "sources": [
    {
      "documentId": "product-overview",
      "title": "知航企业知识问答平台产品概览",
      "section": "核心能力"
    }
  ],
  "toolExecutions": [
    {
      "name": "get_product_inventory",
      "status": "SUCCESS",
      "errorCode": null
    }
  ]
}
```

### 恢复会话

```http
GET /api/conversations/{conversationId}/messages
```

### 错误格式

错误使用 Spring `ProblemDetail`，并包含稳定错误码：

```json
{
  "type": "about:blank",
  "title": "Gateway Timeout",
  "status": 504,
  "detail": "模型服务响应超时，请稍后重试。",
  "code": "UPSTREAM_TIMEOUT",
  "requestId": "UUID"
}
```

## 测试

测试使用 H2 的 MySQL 兼容模式，不访问真实 MySQL，也不调用 DeepSeek：

```powershell
.\mvnw.cmd test
```

如果当前 PowerShell 的 Java `user.home` 被错误识别，可临时执行：

```powershell
$env:MAVEN_OPTS='-Duser.home=C:\Users\<你的用户名>'
mvn test
```

如果出现 `PKIX path building failed`，确认使用的是 Windows 根证书库而不是关闭 SSL。
项目默认已处理该情况；其他操作系统需要更新所使用 JDK 的 CA 证书。

## 本地真实调用

先启动应用，再运行：

```powershell
.\scripts\live-smoke.ps1
```

脚本会发送普通产品问题、价格库存问题和资料不足问题。它会真实调用 DeepSeek API，可能产生少量费用。

## 演示产品数据

| 编码 | 版本 | 示例年费 | 可售席位 |
|---|---|---:|---:|
| `ZH-START` | 启航版 | 9,800 元 | 30 |
| `ZH-TEAM` | 团队版 | 29,800 元 | 12 |
| `ZH-ENTERPRISE` | 企业版 | 98,000 元 | 5 |

价格和席位只存在 MySQL，不写进 Markdown。因此涉及实时数据的问题必须调用工具，而不是让模型从文档中猜测。

## 当前边界

- 不做注册登录，匿名会话以 UUID 区分。
- 不做流式输出。
- 不引入向量数据库，FAQ 使用轻量关键词检索。
- 只有一个只读工具，不包含多 Agent。
- 自动建表仅用于本地教学；生产环境应改用 Flyway/Liquibase。

类职责和请求时序见 [docs/agent-walkthrough.md](docs/agent-walkthrough.md)。
