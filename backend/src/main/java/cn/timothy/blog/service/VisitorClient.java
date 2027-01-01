package cn.timothy.blog.service;

import java.util.Locale;

record VisitorClient(String device, String os, String browser) {
    static VisitorClient parse(String agent) {
        String ua = agent.toLowerCase(Locale.ROOT);
        boolean tablet = ua.contains("ipad") || ua.contains("tablet")
            || ua.contains("android") && !ua.contains("mobile");
        boolean phone = ua.contains("iphone") || ua.contains("mobile") || ua.contains("android");
        String os = ua.contains("android") ? "Android" : ua.contains("ipad") ? "iPadOS"
            : ua.contains("iphone") ? "iOS" : ua.contains("windows") ? "Windows"
            : ua.contains("macintosh") ? "macOS" : ua.contains("linux") ? "Linux" : "其他";
        String device = tablet ? "平板" : phone ? "手机" : os.equals("其他") ? "未知" : "电脑";
        String browser = ua.contains("micromessenger") ? "微信" : ua.contains("edg/") || ua.contains("edga/")
            || ua.contains("edgios/") ? "Edge" : ua.contains("qqbrowser") ? "QQ 浏览器"
            : ua.contains("ucbrowser") ? "UC 浏览器" : ua.contains("samsungbrowser") ? "Samsung Internet"
            : ua.contains("firefox") || ua.contains("fxios") ? "Firefox" : ua.contains("opr/") ? "Opera"
            : ua.contains("chrome") || ua.contains("crios") ? "Chrome" : ua.contains("safari") ? "Safari" : "其他";
        return new VisitorClient(device, os, browser);
    }
}
