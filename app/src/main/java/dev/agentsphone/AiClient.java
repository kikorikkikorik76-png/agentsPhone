package dev.agentsphone;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Запросы к четырём провайдерам. Вызывать только из фонового потока. */
final class AiClient {

    static String ask(Provider p, String key, String model, String system, String text, String jpegBase64)
            throws IOException, JSONException {
        String url = p == Provider.CLAUDE ? p.base + "/messages"
                : p == Provider.GEMINI ? p.base + "/models/" + model + ":generateContent"
                : p.base + "/chat/completions";
        JSONObject body = body(p, model, system, text, jpegBase64);
        return parse(p, http(p, key, url, body));
    }

    /** Видео принимает только Gemini. */
    static String askVideo(String key, String model, String system, String text, String mp4Base64)
            throws IOException, JSONException {
        Provider p = Provider.GEMINI;
        String url = p.base + "/models/" + model + ":generateContent";
        JSONObject video = new JSONObject().put("inline_data",
                new JSONObject().put("mime_type", "video/mp4").put("data", mp4Base64));
        video.put("videoMetadata", new JSONObject().put("fps", Clip.FPS));
        JSONObject body = new JSONObject()
                .put("system_instruction", new JSONObject().put("parts",
                        new JSONArray().put(new JSONObject().put("text", system))))
                .put("contents", new JSONArray().put(new JSONObject().put("role", "user")
                        .put("parts", new JSONArray().put(video).put(new JSONObject().put("text", text)))));
        try {
            return parse(p, http(p, key, url, body));
        } catch (IOException e) {
            if (e.getMessage() == null || !e.getMessage().contains("ошибка 400")) throw e;
            video.remove("videoMetadata"); // модель не умеет менять частоту кадров
            return parse(p, http(p, key, url, body));
        }
    }

    static JSONObject body(Provider p, String model, String system, String text, String img) throws JSONException {
        JSONObject body = new JSONObject();
        if (p == Provider.GEMINI) {
            JSONArray parts = new JSONArray()
                    .put(new JSONObject().put("text", text))
                    .put(new JSONObject().put("inline_data",
                            new JSONObject().put("mime_type", "image/jpeg").put("data", img)));
            body.put("system_instruction", new JSONObject().put("parts",
                    new JSONArray().put(new JSONObject().put("text", system))));
            body.put("contents", new JSONArray().put(new JSONObject().put("role", "user").put("parts", parts)));
            return body;
        }
        JSONArray content = new JSONArray().put(new JSONObject().put("type", "text").put("text", text));
        JSONArray messages = new JSONArray();
        if (p == Provider.CLAUDE) {
            content.put(new JSONObject().put("type", "image").put("source",
                    new JSONObject().put("type", "base64").put("media_type", "image/jpeg").put("data", img)));
            body.put("system", system);
            body.put("max_tokens", 4096);
        } else {
            content.put(new JSONObject().put("type", "image_url").put("image_url",
                    new JSONObject().put("url", "data:image/jpeg;base64," + img)));
            messages.put(new JSONObject().put("role", "system").put("content", system));
        }
        messages.put(new JSONObject().put("role", "user").put("content", content));
        return body.put("model", model).put("messages", messages);
    }

    static String parse(Provider p, JSONObject r) throws JSONException, IOException {
        StringBuilder out = new StringBuilder();
        if (p == Provider.CLAUDE) {
            JSONArray c = r.getJSONArray("content");
            for (int i = 0; i < c.length(); i++) {
                JSONObject block = c.getJSONObject(i);
                if ("text".equals(block.optString("type"))) out.append(block.optString("text"));
            }
        } else if (p == Provider.GEMINI) {
            JSONArray candidates = r.optJSONArray("candidates");
            JSONObject content = candidates == null ? null : candidates.getJSONObject(0).optJSONObject("content");
            JSONArray parts = content == null ? null : content.optJSONArray("parts");
            for (int i = 0; parts != null && i < parts.length(); i++) {
                JSONObject part = parts.getJSONObject(i);
                if (!part.optBoolean("thought")) out.append(part.optString("text"));
            }
        } else {
            JSONObject m = r.getJSONArray("choices").getJSONObject(0).getJSONObject("message");
            if (!m.isNull("content")) out.append(m.optString("content"));
        }
        if (out.toString().trim().isEmpty()) throw new IOException("ИИ прислал пустой ответ");
        return out.toString().trim();
    }

    /** Список моделей, доступных этому ключу. */
    static List<String> models(Provider p, String key) throws IOException, JSONException {
        String url = p.base + "/models" + (p == Provider.GEMINI ? "?pageSize=200"
                : p == Provider.CLAUDE ? "?limit=100" : "");
        JSONObject r = http(p, key, url, null);
        JSONArray a = r.getJSONArray(p == Provider.GEMINI ? "models" : "data");
        List<String> out = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.getJSONObject(i);
            String id = p == Provider.GEMINI ? m.optString("name").replace("models/", "") : m.optString("id");
            if (!id.isEmpty()) out.add(id);
        }
        Collections.sort(out);
        return out;
    }

    private static JSONObject http(Provider p, String key, String url, JSONObject body)
            throws IOException, JSONException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(20_000);
            c.setReadTimeout(120_000);
            c.setInstanceFollowRedirects(false);
            if (p == Provider.CLAUDE) {
                c.setRequestProperty("x-api-key", key);
                c.setRequestProperty("anthropic-version", "2023-06-01");
            } else if (p == Provider.GEMINI) {
                c.setRequestProperty("x-goog-api-key", key);
            } else {
                c.setRequestProperty("Authorization", "Bearer " + key);
            }
            if (body != null) {
                c.setRequestMethod("POST");
                c.setDoOutput(true);
                c.setRequestProperty("Content-Type", "application/json");
                try (OutputStream o = c.getOutputStream()) {
                    o.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = c.getResponseCode();
            String s = read(code < 300 ? c.getInputStream() : c.getErrorStream());
            if (code >= 300) {
                String msg = s;
                try { msg = new JSONObject(s).getJSONObject("error").getString("message"); }
                catch (JSONException ignored) { }
                throw new IOException(p.title + " ошибка " + code + ": "
                        + msg.substring(0, Math.min(msg.length(), 300)));
            }
            return new JSONObject(s);
        } finally {
            c.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        try (InputStream i = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] b = new byte[8192];
            for (int n; (n = i.read(b)) > 0; ) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }
}
