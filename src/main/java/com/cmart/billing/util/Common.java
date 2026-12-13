package com.cmart.billing.util;

import static com.cmart.billing.util.AppConfigProperties.getConfig;

public class Common {

    private Common() {
    }

    public static void printLog(String message) {
        Object printLogFlag = getConfig("is_print_log");
        boolean enabled = Boolean.parseBoolean(printLogFlag.toString().trim());
        if (enabled && message != null) {
            System.out.println(message);
        }
    }

    public static Integer resolveMaxInactiveInterval() {
        Object setMaxInactiveInterval = getConfig("set_max_inactive_interval");
        System.out.println("Integer.parseInt(setMaxInactiveInterval.toString().trim())");
        System.out.println(Integer.parseInt(setMaxInactiveInterval.toString().trim()));
        return Integer.parseInt(setMaxInactiveInterval.toString().trim());
    }
}