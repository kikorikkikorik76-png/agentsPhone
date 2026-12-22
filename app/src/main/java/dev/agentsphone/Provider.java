package dev.agentsphone;

enum Provider {
    CLAUDE("Claude", "claude-sonnet-5-6", "https://api.anthropic.com/v1"),
    OPENAI("OpenAI", "gpt-6.1-sol", "https://api.openai.com/v1"),
    GEMINI("Gemini", "gemini-3.8-flash", "https://generativelanguage.googleapis.com/v1beta"),
    DEEPSEEK("DeepSeek", "deepseek-flash", "https://api.deepseek.com");

    final String title;
    final String defaultModel;
    final String base;

    Provider(String title, String defaultModel, String base) {
        this.title = title;
        this.defaultModel = defaultModel;
        this.base = base;
    }
}
