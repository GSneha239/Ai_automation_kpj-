package com.kpj.core;

import java.nio.file.*;
import java.util.*;

/**
 * Builds the standard-format, self-contained HTML test report:
 *  - purple gradient header (#667eea -> #764ba2)
 *  - Test Summary table
 *  - Execution Steps table: # / Step Name / Description / Expected / Actual / Status / Screenshot
 *  - screenshots embedded as base64; Screenshot column links to in-page #shot_N anchors
 */
public final class HtmlReport {
    private HtmlReport() {}

    private static final String CSS =
      "*{box-sizing:border-box}body{margin:0;font-family:'Segoe UI',Roboto,Helvetica,Arial,sans-serif;background:#f4f5f7;color:#2d2d2d;line-height:1.5}" +
      ".header{background:linear-gradient(135deg,#667eea 0%,#764ba2 100%);color:#fff;padding:36px 40px;box-shadow:0 4px 12px rgba(0,0,0,.15)}" +
      ".header h1{margin:0 0 6px;font-size:28px;font-weight:600}.header p{margin:2px 0;opacity:.92;font-size:14px}" +
      ".container{max-width:1180px;margin:28px auto;padding:0 20px 60px}" +
      "h2{font-size:20px;color:#4a3b78;border-left:4px solid #764ba2;padding-left:12px;margin:34px 0 14px}" +
      "table{width:100%;border-collapse:collapse;background:#fff;box-shadow:0 1px 4px rgba(0,0,0,.08);border-radius:6px;overflow:hidden}" +
      "th,td{padding:11px 14px;text-align:left;border-bottom:1px solid #ececf1;font-size:14px;vertical-align:top}" +
      "thead th{background:linear-gradient(135deg,#667eea 0%,#764ba2 100%);color:#fff;font-weight:600;letter-spacing:.3px}" +
      "tbody tr:nth-child(even){background:#faf9fc}tbody tr:hover{background:#f0ecfa}" +
      ".summary-table td:first-child{font-weight:600;width:280px;color:#4a3b78}" +
      ".status{display:inline-block;padding:3px 10px;border-radius:12px;font-size:12px;font-weight:700;letter-spacing:.4px}" +
      ".pass{background:#e3f7e8;color:#1b8a3d;border:1px solid #b6e6c4}.manual{background:#fff3d6;color:#9a6b00;border:1px solid #f3dca0}" +
      ".fail{background:#fde2e2;color:#b3261e;border:1px solid #f3b0b0}" +
      ".skip{background:#e8eaf2;color:#4a5578;border:1px solid #c8cee0}" +
      ".blocked{background:#fff0e0;color:#a5520b;border:1px solid #f2c79b}" +
      ".step-num{text-align:center;font-weight:700;color:#764ba2;width:42px}" +
      "td a{color:#667eea;text-decoration:none;font-weight:600}td a:hover{text-decoration:underline;color:#764ba2}" +
      ".note{background:#fff8e6;border:1px solid #f0d99b;border-radius:6px;padding:12px 16px;margin:18px 0;font-size:13.5px;color:#7a5b10}" +
      ".footer{text-align:center;color:#9a9aa5;font-size:12px;margin-top:40px}" +
      ".gallery figure{margin:0 0 26px;background:#fff;border:1px solid #ececf1;border-radius:6px;box-shadow:0 1px 4px rgba(0,0,0,.08);overflow:hidden}" +
      ".gallery figcaption{background:#f0ecfa;color:#4a3b78;font-weight:600;font-size:13px;padding:8px 14px;display:flex;justify-content:space-between;align-items:center}" +
      ".gallery figcaption .back{font-weight:500;font-size:12px}.gallery img{display:block;max-width:100%;height:auto}";

    /** steps rows: {n, name, desc, expected, actual, status, screenshotBase64}. Screenshots are embedded
     *  directly from the base64 in each step (index 6) — no image files are read from or written to disk. */
    public static void write(Path dir, String fileName, String title, String app, String module, String note,
                             List<String[]> summaryRows, List<String[]> steps) {
        long pass = steps.stream().filter(s -> s[5].equalsIgnoreCase("PASS")).count();
        long manual = steps.stream().filter(s -> s[5].equalsIgnoreCase("MANUAL")).count();
        long skip = steps.stream().filter(s -> s[5].equalsIgnoreCase("SKIPPED")).count();
        long fail = steps.stream().filter(s -> s[5].equalsIgnoreCase("FAIL")).count();
        long blocked = steps.stream().filter(s -> s[5].equalsIgnoreCase("BLOCKED")).count();   // missing test data - shown only when present

        StringBuilder sum = new StringBuilder();
        for (String[] kv : summaryRows) sum.append("<tr><td>").append(esc(kv[0])).append("</td><td>").append(esc(kv[1])).append("</td></tr>");
        sum.append("<tr><td>Total / Passed / Manual / Skipped / Failed</td><td>").append(steps.size()).append(" / ").append(pass)
           .append(" / ").append(manual).append(" / ").append(skip).append(" / ").append(fail).append("</td></tr>");
        if (blocked > 0) sum.append("<tr><td>Blocked (required test data / environment missing)</td><td>").append(blocked).append("</td></tr>");
        sum.append("<tr><td>Overall Result</td><td><span class='status ").append(fail==0?"pass'>PASS":"fail'>FAIL").append("</span></td></tr>");

        StringBuilder rows = new StringBuilder(), gal = new StringBuilder();
        for (String[] s : steps) {
            String cls = s[5].equalsIgnoreCase("PASS") ? "pass" : s[5].equalsIgnoreCase("MANUAL") ? "manual"
                    : s[5].equalsIgnoreCase("SKIPPED") ? "skip" : s[5].equalsIgnoreCase("BLOCKED") ? "blocked" : "fail";
            boolean hasShot = s[6] != null && !s[6].isEmpty();
            rows.append("<tr><td class='step-num'>").append(s[0]).append("</td><td>").append(esc(s[1])).append("</td><td>")
                .append(esc(s[2])).append("</td><td>").append(esc(s[3])).append("</td><td>").append(esc(s[4]))
                .append("</td><td><span class='status ").append(cls).append("'>").append(s[5])
                .append("</span></td><td>").append(hasShot ? "<a href='#shot_" + s[0] + "'>View</a>" : "&ndash;").append("</td></tr>");
        }
        for (String[] s : steps) {
            if (s[6] == null || s[6].isEmpty()) continue;   // no screenshot for this step
            gal.append("<figure id='shot_").append(s[0]).append("'><figcaption>Step ").append(s[0]).append(": ").append(esc(s[1]))
               .append(" <a href='#top' class='back'>back to top</a></figcaption>")
               .append("<img alt='Step ").append(s[0]).append("' src='data:image/png;base64,").append(s[6]).append("'></figure>");
        }

        String noteHtml = (note == null || note.isBlank()) ? "" : "<div class='note'>" + note + "</div>";
        String html = "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>" +
            "<meta name='viewport' content='width=device-width, initial-scale=1.0'><title>" + esc(title) + " Report</title>" +
            "<style>" + CSS + "</style></head><body>" +
            "<div class='header'><h1>" + esc(title) + " &ndash; Test Execution Report</h1>" +
            "<p><strong>Application:</strong> " + esc(app) + "</p>" +
            "<p><strong>Module:</strong> " + esc(module) + "</p></div>" +
            "<div class='container' id='top'>" + noteHtml +
            "<h2>Test Summary</h2><table class='summary-table'><tbody>" + sum + "</tbody></table>" +
            "<h2>Execution Steps</h2><table><thead><tr><th>#</th><th>Step Name</th><th>Description</th><th>Expected</th>" +
            "<th>Actual</th><th>Status</th><th>Screenshot</th></tr></thead><tbody>" + rows + "</tbody></table>" +
            "<h2>Screenshots</h2><div class='gallery'>" + gal + "</div>" +
            "<div class='footer'>Generated by mcp_kpj (Playwright Java) &middot; DevHIS</div></div></body></html>";

        try { Files.write(dir.resolve(fileName), html.getBytes("UTF-8")); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    // ================================================================== REPORT_TEMPLATE.html layout (opt-in)

    /** Additions to {@link #CSS} for the template layout: Known Defects, Execution Details, responsive tables. Colours as in REPORT_TEMPLATE.html. */
    private static final String TEMPLATE_CSS =
      ".gallery img{width:100%}" +
      ".table-wrap{border-radius:6px;box-shadow:0 1px 4px rgba(0,0,0,.08);overflow-x:auto;background:#fff}.table-wrap table{box-shadow:none}" +
      "td{overflow-wrap:anywhere}.status{white-space:nowrap;overflow-wrap:normal}.steps td:nth-child(6),.steps td:nth-child(7){white-space:nowrap;overflow-wrap:normal}.steps td:nth-child(5){min-width:240px}.steps td:nth-child(2){min-width:150px}" +
      ".defects td:first-child{text-align:center;font-weight:700;color:#764ba2;width:42px}" +
      ".source{display:inline-block;padding:2px 8px;border-radius:10px;font-size:11.5px;font-weight:700;background:#fff3d6;color:#9a6b00;border:1px solid #f3dca0;white-space:nowrap}" +
      ".legend{font-size:13px;color:#5a5a66;margin:-4px 0 12px}" +
      ".details td:first-child{font-weight:600;width:280px;color:#4a3b78}" +
      "@media (max-width:760px){.header{padding:24px 18px}.header h1{font-size:22px}.container{padding:0 10px 40px}" +
      ".summary-table td:first-child,.details td:first-child{width:auto}th,td{padding:9px 10px;font-size:13px}}";

    /** The stylesheet of the REPORT_TEMPLATE.html layout (base + template additions), so other report writers can reuse the framework's design instead of copying it. */
    public static String templateStyles() { return CSS + TEMPLATE_CSS; }

    /** Plain reports only (presentation): drop the "Steps:" label and the "1." / "2." step numbers from a description; the wording itself is untouched. */
    private static String unlabel(String s) {
        if (s == null) return "";
        String t = s.replaceFirst("^\\s*Steps:\\s*", "");
        t = t.replaceAll("(^|\\s)\\d{1,2}\\.\\s+(?=\\S)", "$1");
        return t.trim();
    }

    /**
     * Presentation switch for reports whose scenarios are identified by their descriptive names only. A report file is "plain" when its name
     * (with or without .html) appears in the comma-separated system property {@code devhis.report.plain}; every other report is untouched.
     * Plain reports drop the row-number column, "Step N" captions, step_N.png labels and the defect counter.
     */
    private static boolean plain(String fileName) {
        String v = System.getProperty("devhis.report.plain", "");
        if (v.isBlank() || fileName == null) return false;
        String f = fileName.replaceAll("(?i)\\.html$", "");
        for (String x : v.split(",")) if (x.trim().replaceAll("(?i)\\.html$", "").equalsIgnoreCase(f)) return true;
        return false;
    }

    private static String badgeClass(String status) {
        String s = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (s.equals("PASS")) return "pass";
        if (s.equals("FAIL")) return "fail";
        if (s.equals("BLOCKED")) return "blocked";
        if (s.equals("MANUAL")) return "manual";
        return "skip";   // SKIPPED, NOT RUN, NOT AUTOMATED ...
    }

    /**
     * Writes the report in the exact REPORT_TEMPLATE.html layout, every placeholder filled from the run:
     * header (title, application, module, executed, tester), note box, <b>Test Summary</b> (Test Case / Application URL / Total Steps / Passed /
     * Manual / Failed / Overall Result, plus Blocked / Skipped rows only when there are any), <b>Execution Steps</b>
     * (# / Step Name / Description / Expected / Actual / Status / Screenshot - the link points at the embedded image), <b>Known Defects</b>
     * (manually observed, kept apart from the step counts, each with the status of the automated check that covers it), <b>Execution Details</b>
     * (the test's other summary rows) and <b>Screenshots</b> (base64-embedded, captioned with the step name, back-to-top link).
     *
     * @param steps        {n, name, desc, expected, actual, status, screenshotBase64} - as for {@link #write}
     * @param knownDefects {defect, manual observation, automated check (or ""), automated status}
     */
    public static void writeTemplate(Path dir, String fileName, String title, String app, String module, String note, String testCase,
                                     String executed, String tester, List<String[]> detailRows, List<String[]> steps, List<String[]> knownDefects) {
        final boolean plain = plain(fileName);
        long total = steps.size();
        long pass = count(steps, "PASS"), manual = count(steps, "MANUAL"), fail = count(steps, "FAIL"), blocked = count(steps, "BLOCKED"), skip = count(steps, "SKIPPED");
        String overall = fail > 0 ? "FAIL" : blocked > 0 ? "BLOCKED" : total == 0 ? "NOT RUN" : "PASS";

        StringBuilder sum = new StringBuilder();
        sumRow(sum, "Test Case", esc(testCase));
        sumRow(sum, "Application URL", "<a href='" + escAttr(app) + "'>" + esc(app) + "</a>");
        sumRow(sum, plain ? "Total Scenarios" : "Total Steps", String.valueOf(total));
        sumRow(sum, "Passed", String.valueOf(pass));
        sumRow(sum, "Manual", String.valueOf(manual));
        sumRow(sum, "Failed", String.valueOf(fail));
        if (blocked > 0) sumRow(sum, "Blocked (test data / environment missing)", String.valueOf(blocked));
        if (skip > 0) sumRow(sum, "Skipped", String.valueOf(skip));
        sumRow(sum, "Overall Result", "<span class='status " + badgeClass(overall) + "'>" + overall + "</span>");

        StringBuilder rows = new StringBuilder(), gal = new StringBuilder();
        for (String[] s : steps) {
            boolean hasShot = s[6] != null && !s[6].isEmpty();
            rows.append("<tr>").append(plain ? "" : "<td class='step-num'>" + esc(s[0]) + "</td>").append("<td>").append(esc(s[1])).append("</td><td>").append(esc(plain ? unlabel(s[2]) : s[2]))
                .append("</td><td>").append(esc(s[3])).append("</td><td>").append(esc(s[4])).append("</td><td><span class='status ")
                .append(badgeClass(s[5])).append("'>").append(esc(s[5].toUpperCase(Locale.ROOT))).append("</span></td><td>")
                .append(hasShot ? "<a href='#shot_" + esc(s[0]) + "'>" + (plain ? "View screenshot" : "step_" + esc(s[0]) + ".png") + "</a>" : "&ndash;").append("</td></tr>");
            if (hasShot) gal.append("<figure id='shot_").append(esc(s[0])).append("'><figcaption><span>").append(plain ? "" : "Step " + esc(s[0]) + " &mdash; ")
                .append(esc(s[1])).append(plain ? "" : " (step_" + esc(s[0]) + ".png)").append("</span> <a href='#top' class='back'>&uarr; back to top</a></figcaption>")
                .append("<img alt='").append(plain ? "" : "Step " + escAttr(s[0]) + " - ").append(escAttr(s[1])).append("' src='data:image/png;base64,").append(s[6]).append("'></figure>");
        }
        if (rows.length() == 0) rows.append("<tr><td colspan='7'>No step was executed.</td></tr>");

        StringBuilder defects = new StringBuilder();
        int d = 0;
        for (String[] k : knownDefects) {
            d++;
            String st = k[3] == null || k[3].isBlank() ? "NOT AUTOMATED" : k[3].trim().toUpperCase(Locale.ROOT);
            String meaning = st.equals("FAIL") ? "Confirmed by automation in this run"
                    : st.equals("PASS") ? "Not reproduced by automation in this run (see the check's row)"
                    : st.equals("BLOCKED") ? "Automated check could not run (data missing)"
                    : st.equals("NOT AUTOMATED") ? "Manual observation only" : "Automated check did not complete";
            defects.append("<tr>").append(plain ? "" : "<td>" + d + "</td>").append("<td><strong>").append(esc(k[0])).append("</strong></td><td><span class='source'>Manually observed</span> ")
                   .append(esc(k[1])).append("</td><td>").append(k[2] == null || k[2].isBlank() ? "&ndash;" : esc(k[2])).append("</td><td><span class='status ")
                   .append(badgeClass(st)).append("'>").append(esc(st)).append("</span><br><small>").append(meaning).append("</small></td></tr>");
        }

        StringBuilder det = new StringBuilder();
        for (String[] kv : detailRows) det.append("<tr><td>").append(esc(kv[0])).append("</td><td>").append(esc(kv[1])).append("</td></tr>");

        String noteHtml = (note == null || note.isBlank()) ? "" : "<div class='note'>&#9888;&#65039; <strong>Note:</strong> " + note + "</div>";
        String html = "<!DOCTYPE html><html lang='en'><head><meta charset='UTF-8'>" +
            "<meta name='viewport' content='width=device-width, initial-scale=1.0'><title>" + esc(title) + " Test Report</title>" +
            "<style>" + CSS + TEMPLATE_CSS + "</style></head><body>" +
            "<div class='header'><h1>" + esc(title) + " &ndash; Test Execution Report</h1>" +
            "<p><strong>Application:</strong> " + esc(app) + "</p>" +
            "<p><strong>Module:</strong> " + esc(module) + "</p>" +
            "<p><strong>Executed:</strong> " + esc(executed == null || executed.isBlank() ? "-" : executed) + " &nbsp;|&nbsp; <strong>Tester:</strong> "
                + esc(tester == null || tester.isBlank() ? "-" : tester) + "</p></div>" +
            "<div class='container' id='top'>" + noteHtml +
            "<h2>Test Summary</h2><div class='table-wrap'><table class='summary-table'><tbody>" + sum + "</tbody></table></div>" +
            "<h2>" + (plain ? "Scenario Results" : "Execution Steps") + "</h2><div class='table-wrap'><table class='steps'><thead><tr>" + (plain ? "" : "<th>#</th>") + "<th>" + (plain ? "Scenario" : "Step Name") + "</th><th>" + (plain ? "Pre-conditions / Steps" : "Description") + "</th><th>Expected</th>" +
            "<th>Actual</th><th>Status</th><th>Screenshot</th></tr></thead><tbody>" + rows + "</tbody></table></div>" +
            (knownDefects.isEmpty() ? "" :
                "<h2>Known Defects</h2><p class='legend'>Defects found by manual testing. They are <strong>not</strong> counted in the Test Summary above;"
                + " the last column shows the result of the automated check that covers each one (FAIL there = confirmed by automation).</p>"
                + "<div class='table-wrap'><table class='defects'><thead><tr>" + (plain ? "" : "<th>#</th>") + "<th>Defect</th><th>Manual observation</th><th>Automated check</th>"
                + "<th>Automated result</th></tr></thead><tbody>" + defects + "</tbody></table></div>") +
            (det.length() == 0 ? "" : "<h2>Execution Details</h2><div class='table-wrap'><table class='details'><tbody>" + det + "</tbody></table></div>") +
            "<h2>Screenshots</h2><div class='gallery'>" + (gal.length() == 0 ? "<p class='legend'>No screenshot was captured.</p>" : gal) + "</div>" +
            "<div class='footer'>Generated by Playwright browser automation &middot; " + esc(executed == null ? "" : executed) + "</div></div></body></html>";

        try { Files.write(dir.resolve(fileName), html.getBytes("UTF-8")); }
        catch (Exception e) { throw new RuntimeException(e); }
    }

    /** {@link #esc} plus quotes, for values placed inside a single-quoted attribute. */
    private static String escAttr(String s) { return esc(s).replace("'", "&#39;").replace("\"", "&quot;"); }

    private static long count(List<String[]> steps, String status) { return steps.stream().filter(s -> s[5].equalsIgnoreCase(status)).count(); }

    private static void sumRow(StringBuilder sb, String key, String valueHtml) { sb.append("<tr><td>").append(esc(key)).append("</td><td>").append(valueHtml).append("</td></tr>"); }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
    }
}
