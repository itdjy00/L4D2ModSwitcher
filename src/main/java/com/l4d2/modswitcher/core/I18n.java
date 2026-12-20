package com.l4d2.modswitcher.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.text.MessageFormat;
import java.util.Locale;
import java.util.Properties;

/**
 * 界面文案中枢：按当前语言从 messages*.properties 取文案，支持中英切换与参数化文案。
 *
 * 直接用 UTF-8 加载 Properties，避免 JDK 的 ResourceBundle 默认按 ISO-8859-1 读导致中文乱码，
 * 也避免自定义 ResourceBundle.Control 在静态初始化顺序上的坑。
 */
public final class I18n {

    private static final String BASE = "messages";

    private static Locale locale = autoDetect();
    private static Properties messages = load(locale);

    private I18n() {
    }

    /** 按配置项设置语言："zh"→中文，"en"→英文，其余/空→跟随系统。 */
    public static void init(String language) {
        locale = resolve(language);
        messages = load(locale);
    }

    public static boolean isZh() {
        return locale.getLanguage().startsWith("zh");
    }

    public static String t(String key) {
        return messages.getProperty(key, key);
    }

    public static String t(String key, Object... args) {
        return MessageFormat.format(messages.getProperty(key, key), args);
    }

    private static Locale resolve(String language) {
        if ("zh".equalsIgnoreCase(language)) {
            return Locale.SIMPLIFIED_CHINESE;
        }
        if ("en".equalsIgnoreCase(language)) {
            return Locale.ENGLISH;
        }
        return autoDetect();
    }

    private static Locale autoDetect() {
        return Locale.getDefault().getLanguage().startsWith("zh")
                ? Locale.SIMPLIFIED_CHINESE : Locale.ENGLISH;
    }

    /** 英文为基础，再叠加当前语言的覆盖项；缺失的 key 自动回退英文。 */
    private static Properties load(Locale locale) {
        Properties result = loadFile(BASE + ".properties");
        String lang = locale.getLanguage();
        if (lang != null && !lang.isEmpty()) {
            result.putAll(loadFile(BASE + "_" + lang + ".properties"));
        }
        return result;
    }

    private static Properties loadFile(String resource) {
        Properties props = new Properties();
        try (InputStream in = I18n.class.getResourceAsStream("/" + resource)) {
            if (in != null) {
                props.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
        } catch (IOException ignored) {
            // 资源缺失则保持为空，由上层回退
        }
        return props;
    }
}
