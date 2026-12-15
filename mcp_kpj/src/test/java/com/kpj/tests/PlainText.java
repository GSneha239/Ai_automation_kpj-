package com.kpj.tests;

import java.util.regex.Pattern;

/** Turns a technical actual-result text into plain English for the user-facing report. The technical text is kept for the developer findings. */
public final class PlainText {
    private PlainText() { }

    private static final String[][] RULES = {
            {"FAILURE REASON - APPLICATION DEFECT: ", "Application problem: "},
            {"FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ", "The check could not be completed: "},
            {"SKIPPED - TEST DATA NOT AVAILABLE: ", "Skipped because the needed test data is not available: "},
            {"BLOCKED - Write action restricted: ", "Not run because it would save or change data: "},
            {"BLOCKED – Financial write action restricted: ", "Not run because it would change financial data: "},
    };
    private static final Pattern DURATION = Pattern.compile("\\s*\\|\\s*duration ([\\d.]+) s\\s*$");
    private static final Pattern STACK = Pattern.compile("(?i)(exception - )?Error \\{.*$|TypeError:.*$|\\bat \\$?scope\\S*.*$|\\bat \\S+\\.js.*$");
    private static final Pattern[] DROP = {
            Pattern.compile("(?i)\\b(GET|POST) /?api/\\S*"), Pattern.compile("(?i)/?api/\\S+"), Pattern.compile("https?://\\S+"),
            Pattern.compile("(?i)\\bExecFlag\\s*[=:]?\\s*'?\\w+'?"), Pattern.compile("(?i)\\bFetch \\w+ -> "),
            Pattern.compile("(?i)\\b(GetPatientInfo|GetServices|BloodBagOnSearch|BloodBagOnListForm|GETDATAWASHINGHEADER|fetchItembystoreGet|UpdateChargeConversion|IUD)\\b( (not sent|HTTP \\d+( \\(\\d+ service\\(s\\)\\))?))?,?"),
            Pattern.compile("#/[A-Za-z-]+"), Pattern.compile("(?i)\\bng-[a-z-]+\\b"),
    };

    public static String plain(String actual) {
        if (actual == null) return "";
        String t = actual;
        String dur = "";
        var m = DURATION.matcher(t);
        if (m.find()) { dur = " (took " + m.group(1) + " s)"; t = t.substring(0, m.start()); }
        for (String[] r : RULES) t = t.replace(r[0], r[1]);
        t = STACK.matcher(t).replaceAll("an unexpected script error was recorded");
        t = t.replaceAll("(?i)HTTP 5\\d\\d", "a server error").replaceAll("(?i)HTTP [1-4]\\d\\d", "a normal server reply");
        for (Pattern p : DROP) t = p.matcher(t).replaceAll("");
        t = t.replaceAll("(?i)\\bwrite requests? (attempted|during the case)[: ]*\\d*", "")
             .replaceAll("(?i)\\bscreen API calls?.*$", "")
             .replaceAll("\\s{2,}", " ").replaceAll("\\s+([,;:.)])", "$1").replaceAll("([(,;])\\s*[,;]", "$1").replaceAll("\\(\\s*\\)", "")
             .replaceAll("[,;:]\\s*$", "").trim();
        if (t.length() > 500) t = t.substring(0, 500).replaceAll("\\s+\\S*$", "") + " ...";
        return t + dur;
    }

    /** True when {@link #plain} changed the wording beyond the duration note. */
    public static boolean differs(String actual, String plain) {
        return actual != null && !actual.replaceAll("\\s*\\|\\s*duration [\\d.]+ s\\s*$", "").equals(plain.replaceAll("\\s*\\(took [\\d.]+ s\\)$", ""));
    }
}
