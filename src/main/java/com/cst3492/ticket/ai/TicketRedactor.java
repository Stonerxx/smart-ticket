package com.cst3492.ticket.ai;

import java.text.Normalizer;
import java.util.regex.Pattern;

/** Best-effort masking of ticket fields only. Never mutate the stored ticket. */
final class TicketRedactor {
    // A credential can contain spaces and punctuation. Drop the rest of its line.
    private static final Pattern SECRET = Pattern.compile(
            "(?i)(?:密码|口令|密钥|验证码|令牌|password|passwd|api[ _-]?key|access[ _-]?token|token|secret|authorization)"
            + "[\"']?\\s*(?:[:=]|是|为|\\h+)\\s*[^\\r\\n]+|\\bbearer\\s+\\S+|\\bsk-[a-z0-9_-]{8,}");
    private static final Pattern CONTACT = Pattern.compile(
            "(?i)(?:姓名|联系人|收件人|住址|地址|学号|工号|账号|身份证号?|银行卡号?|电话|手机号码?|手机号|邮箱|"
            + "employee[ _-]?id|student[ _-]?id|username|address|phone|name)"
            + "[\"']?\\s*(?:[:=]|是|为|\\h+)\\s*[^,，;；。\\r\\n]+");
    private static final Pattern EMAIL = Pattern.compile("(?i)[a-z0-9._%+-]++@[a-z0-9.-]+\\.[a-z]{2,}");
    private static final Pattern NUMBER = Pattern.compile(
            "(?<!\\d)\\+?\\d(?:[ ()-]*\\d){6,}[xX]?(?!\\d)");
    private static final Pattern IPV4 = Pattern.compile("(?<!\\d)(?:\\d{1,3}\\.){3}\\d{1,3}(?!\\d)");

    private TicketRedactor() {
    }

    static String mask(String value) {
        String safe = Normalizer.normalize(value, Normalizer.Form.NFKC);
        safe = SECRET.matcher(safe).replaceAll("[凭据已隐藏]");
        safe = CONTACT.matcher(safe).replaceAll("[个人信息已隐藏]");
        safe = EMAIL.matcher(safe).replaceAll("[邮箱已隐藏]");
        safe = NUMBER.matcher(safe).replaceAll("[号码已隐藏]");
        return IPV4.matcher(safe).replaceAll("[IP已隐藏]");
    }
}
