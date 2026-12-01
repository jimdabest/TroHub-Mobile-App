package me.ihqqq.trohub.util;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIpUtils {
    private ClientIpUtils() {}

    public static String resolve(HttpServletRequest http) {
        String ip = http.getRemoteAddr();
        if (ip == null || ip.isBlank()) {
            return "127.0.0.1";
        }
        if (ip.startsWith("::ffff:")) {
            ip = ip.substring(7);
        }
        // VNPay yêu cầu IPv4; IPv6 thật (hoặc ::1) quy về 127.0.0.1
        return ip.contains(":") ? "127.0.0.1" : ip;
    }

    public static String resolveBaseUrl(HttpServletRequest http) {
        if (http == null) return null;
        String scheme = http.getScheme();
        String host = http.getServerName();
        int port = http.getServerPort();
        String contextPath = http.getContextPath() != null ? http.getContextPath() : "";
        boolean defaultPort = ("http".equalsIgnoreCase(scheme) && port == 80)
                || ("https".equalsIgnoreCase(scheme) && port == 443);
        String portPart = defaultPort ? "" : ":" + port;
        return scheme + "://" + host + portPart + contextPath;
    }

    public static String resolveReturnUrl(String configuredUrl, String requestBaseUrl, String pathSuffix) {
        if (requestBaseUrl != null && !requestBaseUrl.isBlank()) {
            if (isPrivateOrBlankUrl(configuredUrl)) {
                return requestBaseUrl + pathSuffix;
            }
        }
        return configuredUrl;
    }

    private static boolean isPrivateOrBlankUrl(String url) {
        if (url == null || url.isBlank()) return true;
        try {
            String host = java.net.URI.create(url).getHost();
            if (host == null || host.isBlank()) return true;
            return host.equalsIgnoreCase("localhost")
                    || host.equals("127.0.0.1")
                    || host.equals("10.0.2.2")
                    || host.startsWith("192.168.")
                    || host.startsWith("10.")
                    || host.matches("^172\\.(1[6-9]|2\\d|3[0-1])\\..*");
        } catch (Exception e) {
            return true;
        }
    }
}