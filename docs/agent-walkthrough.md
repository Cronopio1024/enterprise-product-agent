# Agent 代码走读

## 一次普通问答

1. `ChatController` 接收 `POST /api/chat`，完成 JSON 和参数校验。
2. `AgentService` 通过 `ConversationService` 创建或读取会话。
3. `KnowledgeService` 从 classpath 下的 Markdown 加载段落，切分并计算关键词分数。
4. `PromptBuilder` 把系统规则、检索资料、最近十轮消息和当前问题组合成模型消息。
5. `DeepSeekClient` 通过 `RestClient` 调用 `/chat/completions`。
6. `AgentService` 提取 `choices[0].message.content`。
7. `ConversationService` 保存助手回答和引用来源，`RequestLogRepository` 保存耗时、token 和状态。
8. `ChatController` 返回 `conversationId`、回答、来源和工具执行摘要。

## 一次价格查询

1. 模型第一次响应没有文本，而是包含 `tool_calls`。
2. `AgentService` 把原始 assistant 消息追加到消息列表。
3. `ToolRegistry` 根据工具名找到 `ProductInventoryTool`。
4. 工具校验 `productCode`，通过 `ProductRepository` 查询 MySQL。
5. 工具输出 JSON，`AgentService` 以 `role=tool` 和对应 `tool_call_id` 追加结果。
6. `DeepSeekClient` 发起第二轮请求，模型根据工具结果生成最终回答。
7. 工具执行状态、最终回答和请求信息分别写入对应数据表。

## 核心类

| 类 | 责任 |
|---|---|
| `ChatController` | HTTP 入口、参数校验、响应返回 |
| `AgentService` | 编排历史、检索、Prompt、模型调用和工具循环 |
| `DeepSeekClient` | DeepSeek 协议、认证头、超时和上游错误映射 |
| `PromptBuilder` | 系统约束和知识上下文 |
| `KnowledgeService` | Markdown 加载、分段、中文词项打分和 Top 3 检索 |
| `ToolRegistry` | 工具定义与按名称查找 |
| `ProductInventoryTool` | 参数校验、产品查询和工具 JSON |
| `ConversationService` | 会话、历史、来源和工具摘要持久化 |
| `GlobalExceptionHandler` | 将异常转换为带 `code`、`requestId` 的 ProblemDetail |

## 数据流边界

- 浏览器永远拿不到 `DEEPSEEK_API_KEY` 或数据库密码。
- 价格和库存优先来自工具查询，模型只负责决定调用并组织语言。
- 知识引用由后端检索结果直接返回，不能只依赖模型自行声明。
- 外部模型调用不包在长数据库事务中，避免一次慢请求长期占用连接。

## 建议亲手修改的练习

1. 修改 `ProductInventoryTool` 的初始库存，再发起价格库存问题，观察工具结果变化。
2. 在 `knowledge/faq.md` 增加一条 FAQ，问一个原来没有覆盖的问题。
3. 给 `AgentServiceTest` 增加“第二轮仍然请求工具”的失败用例。
4. 把 `DeepSeekClient` 的读取超时临时改小，观察 `UPSTREAM_TIMEOUT` 如何传到浏览器。
