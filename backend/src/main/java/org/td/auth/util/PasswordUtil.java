package org.td.auth.util;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.BCrypt;

/**
 * 密码哈希统一入口：只允许 BCrypt 密文落库。
 */
public final class PasswordUtil {

    private PasswordUtil() {
    }

    public static String encode(String rawPassword) {
        if (StrUtil.isBlank(rawPassword)) {
            return null;
        }
        return BCrypt.hashpw(rawPassword);
    }

    public static boolean matches(String rawPassword, String encodedPassword) {
        if (StrUtil.isBlank(rawPassword) || StrUtil.isBlank(encodedPassword)) {
            return false;
        }
        try {
            return BCrypt.checkpw(rawPassword, encodedPassword);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
