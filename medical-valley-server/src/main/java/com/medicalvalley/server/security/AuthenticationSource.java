package com.medicalvalley.server.security;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 只读取容器对端，不自行解析任何转发头。代理重写remoteAddr的信任配置须由部署核实。 */
@Component
public class AuthenticationSource {
    public String current() {
        var attributes = RequestContextHolder.getRequestAttributes();
        if (!(attributes instanceof ServletRequestAttributes servlet)) return "internal";
        return canonical(servlet.getRequest().getRemoteAddr());
    }
    static String canonical(String address) {
        // 仅解析IP字面量，绝不做来自用户输入的DNS查询；IPv6展开/压缩及IPv4映射归一。
        if (address == null || address.length() > 80 || !address.matches("[0-9a-fA-F:.%]+")) return "unknown";
        String literal = address.split("%", 2)[0];
        // 十六进制字母组成的主机名也能通过上面的字符集检查，须明确排除，避免DNS。
        if (!literal.contains(":")) {
            String[] parts=literal.split("\\.", -1);
            if (parts.length!=4) return "unknown";
            for (String part:parts) {
                if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part)>255) return "unknown";
            }
        }
        try { return InetAddress.getByName(literal).getHostAddress(); }
        catch (UnknownHostException ignored) { return "unknown"; }
    }
}
