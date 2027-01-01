package cn.timothy.blog.service;

import jakarta.annotation.PreDestroy;
import java.net.InetAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import org.lionsoul.ip2region.service.Config;
import org.lionsoul.ip2region.service.Ip2Region;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class VisitorLocation {
    public record Region(String country, String province, String city, String isp) {}
    private static final Region UNKNOWN = new Region("未知", "", "", "");
    private final Ip2Region lookup;

    public VisitorLocation(@Value("${blog.analytics.geo-dir:}") String directory) {
        lookup = open(directory);
    }

    private Ip2Region open(String directory) {
        if (directory.isBlank()) return null;
        try {
            Path v4 = Path.of(directory, "ip2region_v4.xdb");
            Path v6 = Path.of(directory, "ip2region_v6.xdb");
            Config ipv4 = Files.isRegularFile(v4) ? Config.custom().setCachePolicy(Config.VIndexCache)
                .setSearchers(3).setXdbFile(v4.toFile()).asV4() : null;
            Config ipv6 = Files.isRegularFile(v6) ? Config.custom().setCachePolicy(Config.VIndexCache)
                .setSearchers(3).setXdbFile(v6.toFile()).asV6() : null;
            if (ipv4 != null || ipv6 != null) return Ip2Region.create(ipv4, ipv6);
        } catch (Exception ignored) {
            // A missing or damaged location database must not prevent the blog from starting.
        }
        LoggerFactory.getLogger(getClass()).warn("Offline visitor location database unavailable");
        return null;
    }

    public boolean available() { return lookup != null; }

    public Region resolve(String ip) {
        if (!ip.matches("[0-9a-fA-F:.]+") || (!ip.contains(":") && !ip.matches("[0-9.]+"))) return UNKNOWN;
        try {
            InetAddress address = InetAddress.getByName(ip);
            if (address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isLinkLocalAddress()
                || address.isAnyLocalAddress() || (address.getAddress()[0] & 0xfe) == 0xfc && ip.contains(":")) {
                return new Region("内网", "", "", "");
            }
            if (lookup == null) return UNKNOWN;
            String region = lookup.search(ip);
            if (region == null) return UNKNOWN;
            String[] labels = region.split("\\|", -1);
            if (labels.length < 4) return UNKNOWN;
            for (int i = 0; i < 4; i++) {
                if (labels[i].equals("0")) labels[i] = "";
                if (labels[i].length() > 80) labels[i] = labels[i].substring(0, 80);
            }
            return new Region(labels[0].isBlank() ? "未知" : labels[0], labels[1], labels[2], labels[3]);
        } catch (Exception ignored) {
            return UNKNOWN;
        }
    }

    @PreDestroy
    void close() throws Exception {
        if (lookup != null) lookup.close();
    }
}
