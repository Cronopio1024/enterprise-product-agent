const { createApp, nextTick } = Vue;

createApp({
    data() {
        return {
            conversationId: localStorage.getItem("productAgentConversationId"),
            messages: [],
            input: "",
            loading: false,
            error: "",
            failedMessage: "",
            suggestions: [
                "团队版支持哪些能力？",
                "团队版现在多少钱，还有席位吗？",
                "你们明年一定会涨价吗？"
            ]
        };
    },

    mounted() {
        if (this.conversationId) {
            this.restoreConversation();
        }
    },

    methods: {
        async restoreConversation() {
            try {
                const response = await fetch(
                    `/api/conversations/${encodeURIComponent(this.conversationId)}/messages`
                );
                if (response.status === 404) {
                    this.clearSession();
                    return;
                }
                if (!response.ok) {
                    throw new Error("无法恢复上次会话。");
                }
                const data = await response.json();
                this.messages = data.messages || [];
                await this.scrollToBottom();
            } catch (error) {
                this.error = error.message || "无法恢复上次会话。";
            }
        },

        async send() {
            const content = this.input.trim();
            if (!content || this.loading) {
                return;
            }

            this.input = "";
            this.messages.push({
                role: "user",
                content,
                createdAt: new Date().toISOString(),
                sources: [],
                toolExecutions: []
            });
            await this.requestAnswer(content);
        },

        async requestAnswer(content) {
            this.loading = true;
            this.error = "";
            this.failedMessage = "";
            await this.scrollToBottom();

            try {
                const response = await fetch("/api/chat", {
                    method: "POST",
                    headers: { "Content-Type": "application/json" },
                    body: JSON.stringify({
                        conversationId: this.conversationId,
                        message: content
                    })
                });

                const data = await response.json().catch(() => ({}));
                if (!response.ok) {
                    throw new Error(data.detail || "问答服务暂时不可用，请稍后重试。");
                }

                this.conversationId = data.conversationId;
                localStorage.setItem(
                    "productAgentConversationId",
                    this.conversationId
                );
                this.messages.push({
                    role: "assistant",
                    content: data.answer,
                    createdAt: new Date().toISOString(),
                    sources: data.sources || [],
                    toolExecutions: data.toolExecutions || []
                });
            } catch (error) {
                this.failedMessage = content;
                this.error = error.message || "问答服务暂时不可用，请稍后重试。";
            } finally {
                this.loading = false;
                await this.scrollToBottom();
            }
        },

        async retry() {
            if (!this.failedMessage || this.loading) {
                return;
            }
            const content = this.failedMessage;
            this.failedMessage = "";
            await this.requestAnswer(content);
        },

        useSuggestion(text) {
            if (this.loading) {
                return;
            }
            this.input = text;
            this.send();
        },

        newConversation() {
            if (this.loading) {
                return;
            }
            this.clearSession();
            this.messages = [];
            this.error = "";
            this.failedMessage = "";
            this.input = "";
        },

        clearSession() {
            this.conversationId = null;
            localStorage.removeItem("productAgentConversationId");
        },

        formatTime(value) {
            return new Intl.DateTimeFormat("zh-CN", {
                hour: "2-digit",
                minute: "2-digit"
            }).format(new Date(value));
        },

        plainText(value) {
            return String(value || "")
                .replace(/\*\*(.*?)\*\*/g, "$1")
                .replace(/`([^`]+)`/g, "$1");
        },

        async scrollToBottom() {
            await nextTick();
            const panel = this.$refs.chatPanel;
            if (panel) {
                panel.scrollTop = panel.scrollHeight;
            }
        }
    }
}).mount("#app");
