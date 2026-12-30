package com.morgado.nfe;

public final class CnpjValidator {
    private static final int[] W1 = {5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};
    private static final int[] W2 = {6, 5, 4, 3, 2, 9, 8, 7, 6, 5, 4, 3, 2};

    private CnpjValidator() {}

    public static String digitsOnly(String value) {
        return value == null ? "" : value.replaceAll("\\D", "");
    }

    public static boolean isValidCnpj(String raw) {
        String c = digitsOnly(raw);
        if (c.length() != 14 || c.chars().distinct().count() == 1) {
            return false;
        }
        int d1 = calcMod11(c.substring(0, 12), W1);
        int d2 = calcMod11(c.substring(0, 12) + d1, W2);
        return (c.charAt(12) - '0') == d1 && (c.charAt(13) - '0') == d2;
    }

    public static boolean isValidChaveAcesso(String raw) {
        String k = digitsOnly(raw);
        if (k.length() != 44) {
            return false;
        }
        int sum = 0;
        int weight = 2;
        for (int i = 42; i >= 0; i--) {
            sum += (k.charAt(i) - '0') * weight;
            weight = (weight == 9) ? 2 : weight + 1;
        }
        int mod = sum % 11;
        int expectedDv = (mod < 2) ? 0 : (11 - mod);
        return (k.charAt(43) - '0') == expectedDv;
    }

    public static String formatCnpj(String raw) {
        String c = digitsOnly(raw);
        if (c.length() != 14) return raw == null ? "" : raw;
        return c.substring(0, 2) + "." + c.substring(2, 5) + "." + c.substring(5, 8)
                + "/" + c.substring(8, 12) + "-" + c.substring(12, 14);
    }

    private static int calcMod11(String base, int[] weights) {
        int sum = 0;
        for (int i = 0; i < weights.length; i++) {
            sum += (base.charAt(i) - '0') * weights[i];
        }
        int mod = sum % 11;
        return (mod < 2) ? 0 : (11 - mod);
    }
}
