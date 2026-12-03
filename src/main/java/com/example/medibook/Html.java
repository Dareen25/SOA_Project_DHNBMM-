package com.example.medibook;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public final class Html {
    private Html() { }

    public static String esc(Object value) {
        if (value == null) return "";
        String s = value.toString();
        StringBuilder out = new StringBuilder(s.length() + 16);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '&':  out.append("&amp;");  break;
                case '<':  out.append("&lt;");   break;
                case '>':  out.append("&gt;");   break;
                case '"':  out.append("&quot;"); break;
                case '\'': out.append("&#39;");  break;
                default:   out.append(c);
            }
        }
        return out.toString();
    }

    public static String money(double amount) {
        return String.format(Locale.US, "%.2f EGP", amount);
    }

    public static String friendlyDate(String iso) {
        try {
            return LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH));
        } catch (RuntimeException e) {
            return iso;
        }
    }

    public static String clinicName() {
        String t = ApiClient.getProperty("team.number");
        return "MediBook-" + (t == null ? "" : t.trim());
    }
}
