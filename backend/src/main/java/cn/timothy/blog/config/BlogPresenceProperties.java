package cn.timothy.blog.config;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "blog.presence")
public class BlogPresenceProperties {

    private int offlineThresholdMinutes = 3;
    private int viewerWindowMinutes = 5;
    private int maxActivities = 8;
    private String reportToken = "";
    private Map<String, ActivityDefinition> activities = defaultActivities();

    public Map<String, ActivityDefinition> getActivities() {
        return activities;
    }

    public void setActivities(Map<String, ActivityDefinition> activities) {
        this.activities = activities;
    }

    private static Map<String, ActivityDefinition> defaultActivities() {
        Map<String, ActivityDefinition> defaults = new LinkedHashMap<>();
        defaults.put("IDEA", ActivityDefinition.of("作者正在使用 IDEA"));
        defaults.put("WEBSTORM", ActivityDefinition.of("作者正在使用 WebStorm"));
        defaults.put("PYCHARM", ActivityDefinition.of("作者正在使用 PyCharm"));
        defaults.put("VSCODE", ActivityDefinition.of("作者正在使用 VS Code"));
        defaults.put("CURSOR", ActivityDefinition.of("作者正在使用 Cursor"));
        defaults.put("CODEX", ActivityDefinition.of("作者正在使用 Codex"));
        defaults.put("CHATGPT", ActivityDefinition.of("作者正在使用 ChatGPT"));
        defaults.put("CHROME", ActivityDefinition.of("作者正在使用 Chrome"));
        defaults.put("EDGE", ActivityDefinition.of("作者正在使用 Microsoft Edge"));
        defaults.put("WINDOWS_TERMINAL", ActivityDefinition.of("作者正在使用 Windows Terminal"));
        defaults.put("POWERSHELL", ActivityDefinition.of("作者正在使用 PowerShell"));
        defaults.put("CMD", ActivityDefinition.of("作者正在使用 Command Prompt"));
        defaults.put("BROWSER", ActivityDefinition.of("作者正在使用浏览器"));
        defaults.put("TERMINAL", ActivityDefinition.of("作者正在使用终端"));
        defaults.put("WECHAT", ActivityDefinition.of("作者正在使用微信"));
        defaults.put("FEISHU", ActivityDefinition.of("作者正在使用飞书"));
        defaults.put("QQ_MUSIC", ActivityDefinition.music("作者正在听 QQ 音乐"));
        defaults.put("MUSIC", ActivityDefinition.music("作者正在听音乐"));
        defaults.put("GENERIC", ActivityDefinition.detailed("作者正在使用电脑", "作者正在使用："));
        return defaults;
    }

    public static class ActivityDefinition {

        private String label;
        private String detailPrefix;
        private boolean music;

        static ActivityDefinition of(String label) {
            ActivityDefinition definition = new ActivityDefinition();
            definition.label = label;
            return definition;
        }

        static ActivityDefinition detailed(String label, String detailPrefix) {
            ActivityDefinition definition = of(label);
            definition.detailPrefix = detailPrefix;
            return definition;
        }

        static ActivityDefinition music(String label) {
            ActivityDefinition definition = detailed(label, "作者正在听：");
            definition.music = true;
            return definition;
        }

        public String getLabel() {
            return label;
        }

        public void setLabel(String label) {
            this.label = label;
        }

        public String getDetailPrefix() {
            return detailPrefix;
        }

        public void setDetailPrefix(String detailPrefix) {
            this.detailPrefix = detailPrefix;
        }

        public boolean isMusic() {
            return music;
        }

        public void setMusic(boolean music) {
            this.music = music;
        }
    }

    public int getOfflineThresholdMinutes() {
        return offlineThresholdMinutes;
    }

    public void setOfflineThresholdMinutes(int offlineThresholdMinutes) {
        this.offlineThresholdMinutes = offlineThresholdMinutes;
    }

    public int getViewerWindowMinutes() {
        return viewerWindowMinutes;
    }

    public void setViewerWindowMinutes(int viewerWindowMinutes) {
        this.viewerWindowMinutes = viewerWindowMinutes;
    }

    public int getMaxActivities() {
        return maxActivities;
    }

    public void setMaxActivities(int maxActivities) {
        this.maxActivities = maxActivities;
    }

    public String getReportToken() {
        return reportToken;
    }

    public void setReportToken(String reportToken) {
        this.reportToken = reportToken;
    }
}
