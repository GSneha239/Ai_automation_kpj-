package com.kpj.tests.SystemConfiguration_page;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/**
 * HTML report for the System Configuration &gt; Accounting Configuration suite, in the project's standard report template
 * ({@code REPORT_TEMPLATE.html}): purple gradient header, note box, Test Summary table, results table with status badges, screenshots embedded as
 * base64 and linked by in-page anchors (self-contained: no external files, no scripts, no new tabs).
 *
 * <p>Differences from the template's step table, on request for this module: rows are descriptive scenario names (no sequence numbers, no
 * {@code step_N.png} names, no test-case IDs); BLOCKED and SKIPPED statuses are added next to PASS and FAIL; a Remarks column explains every
 * non-PASS row. Only three parts, as in the template: Test Summary, Test Results and Screenshots (no chart, no defect or failure sections). Module-specific: no other report is touched.</p>
 */
public final class AccountingConfigurationReport {

    /** One scenario row. {@code status} is PASS, FAIL, BLOCKED or SKIPPED. */
    public static final class Row {
        public String group = "", name = "", expected = "", actual = "", status = "", remarks = "", screenshotBase64 = "";
    }

    private AccountingConfigurationReport() { }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String multi(String s) { return esc(s).replace("\n", "<br>"); }

    private static String cls(String status) { return status.toLowerCase(Locale.ROOT); }

    private static long count(List<Row> rows, String status) { return rows.stream().filter(r -> r.status.equals(status)).count(); }

    private static String badge(String status) { return "<span class=\"status " + cls(status) + "\">" + status + "</span>"; }

    public static Path write(Path file, List<Row> rows, LocalDateTime started, String application, String tester, String note, String saveProtection,
                             List<String> knownDefects, List<String> technical, String technicalReportName) throws IOException {
        long pass = count(rows, "PASS"), fail = count(rows, "FAIL"), blocked = count(rows, "BLOCKED"), skipped = count(rows, "SKIPPED");
        long total = rows.size();
        String overall, overallClass;
        if (fail > 0) { overall = "FAILED - " + fail + " scenario(s) failed"; overallClass = "fail"; }
        else if (blocked + skipped > 0) { overall = "PASSED, NOT COMPLETE - " + blocked + " blocked, " + skipped + " skipped"; overallClass = "blocked"; }
        else { overall = "PASSED"; overallClass = "pass"; }
        String date = started.format(DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss"));

        StringBuilder h = new StringBuilder(65536);
        h.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"UTF-8\">\n<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n")
         .append("<title>System Configuration - Accounting Configuration Test Report</title>\n<style>\n")
         .append("  * { box-sizing: border-box; }\n")
         .append("  body { margin: 0; font-family: \"Segoe UI\", Roboto, Helvetica, Arial, sans-serif; background: #f4f5f7; color: #2d2d2d; line-height: 1.5; }\n")
         .append("  .header { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); color: #fff; padding: 36px 40px; box-shadow: 0 4px 12px rgba(0,0,0,0.15); }\n")
         .append("  .header h1 { margin: 0 0 6px; font-size: 28px; font-weight: 600; }\n  .header p { margin: 2px 0; opacity: 0.92; font-size: 14px; }\n")
         .append("  .container { max-width: 1180px; margin: 28px auto; padding: 0 20px 60px; }\n")
         .append("  h2 { font-size: 20px; color: #4a3b78; border-left: 4px solid #764ba2; padding-left: 12px; margin: 34px 0 14px; }\n")
         .append("  table { width: 100%; border-collapse: collapse; background: #fff; box-shadow: 0 1px 4px rgba(0,0,0,0.08); border-radius: 6px; overflow: hidden; }\n")
         .append("  th, td { padding: 11px 14px; text-align: left; border-bottom: 1px solid #ececf1; font-size: 14px; vertical-align: top; }\n")
         .append("  thead th { background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); color: #fff; font-weight: 600; letter-spacing: .3px; }\n")
         .append("  tbody tr:nth-child(even) { background: #faf9fc; }\n  tbody tr:hover { background: #f0ecfa; }\n")
         .append("  .summary-table td:first-child { font-weight: 600; width: 280px; color: #4a3b78; }\n")
         .append("  .status { display: inline-block; padding: 3px 10px; border-radius: 12px; font-size: 12px; font-weight: 700; letter-spacing: .4px; }\n")
         .append("  .pass    { background: #e3f7e8; color: #1b8a3d; border: 1px solid #b6e6c4; }\n")
         .append("  .blocked { background: #fff3d6; color: #9a6b00; border: 1px solid #f3dca0; }\n")
         .append("  .fail    { background: #fde2e2; color: #b3261e; border: 1px solid #f3b0b0; }\n")
         .append("  .skipped { background: #ececf1; color: #5f5f6b; border: 1px solid #d4d4dc; }\n")
         .append("  tr.fail-row, tr.fail-row:nth-child(even) { background: #fdf3f3; }\n")
         .append("  td.exp { white-space: pre-line; color: #3a3a46; }\n  td.nowrap { white-space: nowrap; }\n")
         .append("  td a { color: #667eea; text-decoration: none; font-weight: 600; }\n  td a:hover { text-decoration: underline; color: #764ba2; }\n")
         .append("  .note { background: #fff8e6; border: 1px solid #f0d99b; border-radius: 6px; padding: 12px 16px; margin: 18px 0; font-size: 13.5px; color: #7a5b10; }\n")



         .append("  .footer { text-align: center; color: #9a9aa5; font-size: 12px; margin-top: 40px; }\n")
         .append("  .gallery figure { margin: 0 0 26px; background:#fff; border:1px solid #ececf1; border-radius:6px; box-shadow:0 1px 4px rgba(0,0,0,0.08); overflow:hidden; }\n")
         .append("  .gallery figcaption { background:#f0ecfa; color:#4a3b78; font-weight:600; font-size:13px; padding:8px 14px; display:flex; justify-content:space-between; align-items:center; }\n")
         .append("  .gallery figcaption .back { font-weight:500; font-size:12px; color:#667eea; text-decoration:none; }\n  .gallery img { display:block; width:100%; height:auto; }\n")
         .append("</style>\n</head>\n<body>\n  <div class=\"header\">\n    <h1>System Configuration &ndash; Accounting Configuration &ndash; Test Execution Report</h1>\n")
         .append("    <p><strong>Application:</strong> ").append(esc(application)).append("</p>\n")
         .append("    <p><strong>Module:</strong> System Configuration &gt; Accounting Configuration</p>\n")
         .append("    <p><strong>Executed:</strong> ").append(esc(date)).append(" &nbsp;|&nbsp; <strong>Tester:</strong> ").append(esc(tester)).append("</p>\n  </div>\n\n")
         .append("  <div class=\"container\" id=\"top\">\n");
        if (note != null && !note.isEmpty()) h.append("    <div class=\"note\">&#9888;&#65039; <strong>Note:</strong> ").append(esc(note)).append("</div>\n");

        h.append("\n    <h2>Test Summary</h2>\n    <table class=\"summary-table\">\n      <tbody>\n")
         .append("        <tr><td>Module</td><td>System Configuration &ndash; Accounting Configuration</td></tr>\n")
         .append("        <tr><td>Application URL</td><td>").append(esc(application)).append("</td></tr>\n")
         .append("        <tr><td>Total Scenarios</td><td>").append(total).append("</td></tr>\n")
         .append("        <tr><td>Passed</td><td>").append(pass).append("</td></tr>\n")
         .append("        <tr><td>Failed</td><td>").append(fail).append("</td></tr>\n")
         .append("        <tr><td>Blocked</td><td>").append(blocked).append("</td></tr>\n")
         .append("        <tr><td>Skipped</td><td>").append(skipped).append("</td></tr>\n")
         .append("        <tr><td>Save Protection</td><td>").append(esc(saveProtection)).append("</td></tr>\n")
         .append("        <tr><td>Overall Result</td><td><span class=\"status ").append(overallClass).append("\">").append(esc(overall)).append("</span></td></tr>\n")
         .append("      </tbody>\n    </table>\n")
         .append("    <p class=\"muted\">Maven / JUnit counts Blocked and Skipped scenarios together as &ldquo;skipped&rdquo; (").append(blocked + skipped).append(" here).</p>\n")
         ;

        h.append("\n    <h2>Test Results</h2>\n    <table>\n      <thead>\n        <tr>\n          <th>Scenario Name</th><th>Expected Result</th><th>Actual Result</th><th>Status</th><th>Remarks</th><th>Screenshot</th>\n")
         .append("        </tr>\n      </thead>\n      <tbody>\n");
        int shot = 0;
        StringBuilder gallery = new StringBuilder();
        for (Row r : rows) {
            String link = "";
            if (!r.screenshotBase64.isEmpty()) {
                shot++;
                link = "<a href=\"#shot_" + shot + "\">View screenshot</a>";
                gallery.append("      <figure id=\"shot_").append(shot).append("\">\n        <figcaption>").append(esc(r.name)).append(" &mdash; ").append(r.status)
                       .append(" <a href=\"#top\" class=\"back\">&uarr; back to top</a></figcaption>\n        <img alt=\"Screenshot: ").append(esc(r.name))
                       .append("\" src=\"data:image/png;base64,").append(r.screenshotBase64).append("\">\n      </figure>\n");
            }
            h.append("        <tr").append(r.status.equals("FAIL") ? " class=\"fail-row\"" : "").append(">\n          <td><strong>").append(esc(r.name)).append("</strong><br><span class=\"muted\">")
             .append(esc(r.group)).append("</span></td>\n          <td class=\"exp\">").append(esc(r.expected)).append("</td>\n          <td>").append(multi(r.actual))
             .append("</td>\n          <td class=\"nowrap\">").append(badge(r.status)).append("</td>\n          <td>").append(multi(r.remarks)).append("</td>\n          <td class=\"nowrap\">")
             .append(link).append("</td>\n        </tr>\n");
        }
        h.append("      </tbody>\n    </table>\n");

        if (gallery.length() > 0) h.append("\n    <h2>Screenshots</h2>\n    <div class=\"gallery\">\n").append(gallery).append("    </div>\n");
        h.append("\n    <div class=\"footer\">Generated by Playwright browser automation &middot; ").append(esc(date)).append("</div>\n\n  </div>\n</body>\n</html>\n");

        Files.createDirectories(file.toAbsolutePath().getParent());
        Files.write(file, h.toString().getBytes(StandardCharsets.UTF_8));
        return file;
    }

    public static Path defaultFile() { return Paths.get("test-output", "reports", "SystemConfiguration_Accounting_Configuration.html"); }
}
