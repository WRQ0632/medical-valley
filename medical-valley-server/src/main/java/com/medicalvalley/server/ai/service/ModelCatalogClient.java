package com.medicalvalley.server.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.medicalvalley.server.ai.modules.ModelCatalogItem;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/** 只读取模型目录；密钥不写日志、不跟随跳转，不访问本机或内网地址。 */
@Component
public class ModelCatalogClient {
    private final ObjectMapper json;
    private final HttpClient http;
    private final Function<String, InetAddress[]> resolver;

    @Autowired
    public ModelCatalogClient(ObjectMapper json) {
        this(json, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NEVER).build(), host -> {
                    try { return InetAddress.getAllByName(host); }
                    catch (Exception e) { throw new IllegalArgumentException("接口域名无法解析"); }
                });
    }

    ModelCatalogClient(ObjectMapper json, HttpClient http, Function<String, InetAddress[]> resolver) {
        this.json = json;
        this.http = http;
        this.resolver = resolver;
    }

    /** 通过公网 HTTPS 模型目录读取可用模型；不会跟随重定向或记录密钥。
     * @param baseUrl 模型服务基础地址
     * @param apiKey 模型服务密钥
     * @return 去重后的模型目录
     */
    public List<ModelCatalogItem> list(String baseUrl, String apiKey) {
        URI uri = modelsUri(baseUrl);
        InetAddress[] addresses = resolver.apply(uri.getHost());
        if (addresses.length == 0) throw new IllegalArgumentException("接口域名无法解析");
        for (InetAddress address : addresses) {
            if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress()
                    || address.isSiteLocalAddress() || address.isMulticastAddress()
                    || isReserved(address)) {
                throw new IllegalArgumentException("请使用公网 HTTPS 接口地址");
            }
        }
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + apiKey).header("Accept", "application/json").GET().build();
        try {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new IllegalArgumentException("密钥无效或没有模型列表权限");
            }
            if (response.statusCode() != 200) {
                throw new IllegalArgumentException("无法获取模型列表，可手动填写模型名");
            }
            if (response.body().length() > 1_048_576) throw new IllegalArgumentException("模型列表过大，请手动填写模型名");
            return parse(response.body());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalArgumentException("模型列表请求已中断");
        } catch (Exception e) {
            // 不返回远端响应正文或异常细节，避免回显密钥。
            throw new IllegalArgumentException("模型列表读取失败，请检查地址和密钥");
        }
    }

    static URI modelsUri(String baseUrl) {
        try {
            URI base = URI.create(baseUrl.trim());
            if (!"https".equalsIgnoreCase(base.getScheme()) || base.getHost() == null
                    || base.getUserInfo() != null || base.getQuery() != null || base.getFragment() != null) {
                throw new IllegalArgumentException();
            }
            String path = base.getPath() == null ? "" : base.getPath().replaceAll("/+$", "");
            if (path.endsWith("/models") || path.endsWith("/chat/completions")) throw new IllegalArgumentException();
            return new URI("https", null, base.getHost(), base.getPort(), path + "/models", null, null);
        } catch (Exception e) {
            throw new IllegalArgumentException("请填写公网 HTTPS 基础地址");
        }
    }

    private static boolean isReserved(InetAddress address) {
        byte[] bytes = address.getAddress();
        if (bytes.length == 16) return (bytes[0] & 0xfe) == 0xfc;
        int first = bytes[0] & 0xff;
        int second = bytes[1] & 0xff;
        return first == 0 || first >= 224 || (first == 100 && second >= 64 && second <= 127)
                || (first == 198 && (second == 18 || second == 19));
    }

    List<ModelCatalogItem> parse(String body) throws Exception {
        JsonNode data = json.readTree(body).path("data");
        if (!data.isArray()) throw new IllegalArgumentException("服务未返回兼容的模型列表");
        var result = new LinkedHashMap<String, ModelCatalogItem>();
        for (JsonNode item : data) {
            if (!item.path("id").isTextual()) continue;
            String id = item.path("id").asText().trim();
            if (id.isEmpty() || id.length() > 64) continue;
            String name = item.path("name").asText(id);
            String type = item.path("type").asText(item.path("model_type").asText(""));
            String kind = switch (type.toLowerCase(java.util.Locale.ROOT)) {
                case "embedding", "embeddings" -> "embedding";
                case "chat", "chat-completion", "chat_completion" -> "chat";
                case "image", "audio", "rerank", "reranker" -> "other";
                default -> "unknown";
            };
            result.putIfAbsent(id, new ModelCatalogItem(id, name.length() > 128 ? id : name, kind));
            if (result.size() >= 500) break;
        }
        return List.copyOf(result.values());
    }
}
