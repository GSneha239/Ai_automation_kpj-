package com.kpj.pages.Report_page.Report_Console;

import com.microsoft.playwright.Download;
import com.microsoft.playwright.Page;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Report &gt; <b>Report Console</b> &gt; <b>Master Report</b> - Page Object (route {@code #/reportconsole}).
 *
 * <p>The console is the same as for the Investigation Reports (category buttons on the left, the Reports and Filter dropdowns, the Filter Name | Filter Value table with an Add Value popup per filter), so every generic
 * step - choosing the category and the report, adding a filter, ticking a row of its popup, OK - is inherited from {@link Investigation_Reports}; only the category button ({@code #btnli0MasterReport}) is different.</p>
 *
 * <p><b>Show Report does not always open a report tab:</b> a Master report is produced as a <b>file</b> - the console builds it in the browser and clicks a {@code blob:} link, so the browser <i>downloads</i> it (a CSV).
 * {@link #showReportAndCaptureDownload} clicks Show Report, waits for that download (or for the console's "No Data Available!" toast), saves the file and reads it, so a test can check that it was generated, which report it is
 * and that it lists records.</p>
 */
public class Master_Report extends Investigation_Reports {

    public static final String CATEGORY = "Master Report";

    public Master_Report(Page page) { super(page); }

    /** What Show Report produced when the report is downloaded as a file. */
    public static final class DownloadResult {
        /** A file was downloaded. */
        public boolean downloaded;
        public String filename = "";
        public String url = "";
        /** Where the file was saved. */
        public String savedTo = "";
        public long bytes;
        /** Playwright's failure text for the download ("" = completed). */
        public String failure = "";
        /** The file read as UTF-8 text (BOM removed); "" when nothing was downloaded. */
        public String text = "";
        /** The file's non-blank lines. */
        public List<String> lines = new ArrayList<>();
        /** The file is a web page or an error text, not data (e.g. an HTML error page saved as the report). */
        public boolean looksLikeHtml;
        /** The file is a zip container (an .xlsx / .zip), not text. */
        public boolean looksLikeZip;
        /** The report came as an Excel file (.xlsx, since build 2026.12) and its table was read into {@link #text} as CSV. */
        public boolean fromExcel;
        public String diagnostics = "";
        /** When nothing was downloaded: what the screen said instead (e.g. the "No Data Available!" toast). */
        public String errorText = "";
        /** Patient-data mode only: the names of the columns whose values were hidden ({@link #maskPatientData}). */
        public List<String> hidden = new ArrayList<>();
    }

    /**
     * Patient-data mode (Patient Registration - Patient Demographics lists real patients: names, identity and record numbers, birth dates, addresses, telephone numbers, e-mail addresses, next of kin).
     * While it is on, {@link #showReportAndCaptureDownload} NEVER writes the raw download to disk: it reads it from Playwright's temporary copy (deleted at once), hides every column except {@link #PATIENT_DATA_VISIBLE}
     * in memory and saves only that masked text; if masking or saving fails, nothing is kept.
     */
    private boolean patientDataMode = false;

    public void patientDataMode(boolean on) { patientDataMode = on; }

    /** The only columns of a patient-data report whose values stay readable (the hospital the report was run for, and the record status). */
    private static final Pattern PATIENT_DATA_VISIBLE = Pattern.compile("^(location|status)$");

    /** The data rows shown at the top / bottom of the CSV evidence picture; a longer file says how many rows are left out in between. */
    private static final int EVIDENCE_FIRST_ROWS = 40, EVIDENCE_LAST_ROWS = 5;

    /** CSV text as rows of fields (a quoted field may hold commas, doubled quotes and line breaks); rows whose fields are all blank are left out. */
    public static List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        final String s = text == null ? "" : text;
        for (int i = 0; i <= s.length(); i++) {
            final boolean end = i == s.length();
            final char c = end ? '\n' : s.charAt(i);
            if (quoted && !end) {
                if (c != '"') field.append(c);
                else if (i + 1 < s.length() && s.charAt(i + 1) == '"') { field.append('"'); i++; }
                else quoted = false;
            } else if (c == '"' && field.length() == 0) {
                quoted = true;
            } else if (c == ',') {
                row.add(field.toString()); field.setLength(0);
            } else if (c == '\n') {
                row.add(field.toString()); field.setLength(0);
                if (row.stream().anyMatch(f -> !f.trim().isEmpty())) rows.add(row);
                row = new ArrayList<>();
            } else if (c != '\r') {
                field.append(c);
            }
        }
        return rows;
    }

    private static String html(String s) {
        return String.valueOf(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * The <b>evidence picture</b> of a downloaded CSV. A CSV has no screen of its own in the application, so the downloaded file is shown as a table in a temporary tab (file name, size, row and column count above it) and that
     * tab is photographed; the tab is closed again and the console is brought back to the front. A long file shows its first {@value #EVIDENCE_FIRST_ROWS} and last {@value #EVIDENCE_LAST_ROWS} data rows and says how many are left out.
     * The picture is also written to {@code pngFile}. Returns the PNG, or {@code null} when it could not be made (the reason is added to {@link #problems}).
     */
    public byte[] screenshotCsv(DownloadResult r, String reportName, Path pngFile) {
        final List<List<String>> rows = parseCsv(r.text);
        final boolean empty = rows.isEmpty();   // a completely empty download is evidence too: the picture says so
        final List<String> header = empty ? new ArrayList<>() : rows.get(0);
        final int data = Math.max(0, rows.size() - 1);
        int columns = header.size();
        for (List<String> row : rows) columns = Math.max(columns, row.size());
        final boolean cut = data > EVIDENCE_FIRST_ROWS + EVIDENCE_LAST_ROWS + 3;

        StringBuilder t = new StringBuilder("<!doctype html><html><head><meta charset=\"utf-8\"><title>CSV evidence</title><style>"
                + "body{font-family:'Segoe UI',Arial,sans-serif;margin:16px;color:#1f2328;background:#fff}h2{margin:0 0 4px;font-size:18px}.meta{font-size:12.5px;color:#444c56;margin-bottom:10px;word-break:break-all}"
                + "table{border-collapse:collapse;font-size:12px;width:calc(100% - 24px)}th,td{border:1px solid #c9ced6;padding:3px 8px;text-align:left;vertical-align:top}th{background:#8f7564;color:#fff}tr:nth-child(even) td{background:#f6f8fa}"
                + "td.n,th.n{width:40px;text-align:right}td.n{color:#6e7781;background:#eef0f2}tr.gap td{text-align:center;color:#6e5a00;background:#fff8e1;font-style:italic}</style></head><body>");
        t.append("<h2>").append(html(reportName)).append(" - downloaded CSV</h2><div class=\"meta\">File: <b>").append(html(r.filename.replace('_', ' '))).append("</b> &middot; ").append(r.bytes).append(" bytes &middot; <b>")
         .append(data).append(" data row(s)</b>, ").append(columns).append(" column(s) &middot; pictured ").append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss")))
         .append(cut ? " &middot; shown: the first " + EVIDENCE_FIRST_ROWS + " and the last " + EVIDENCE_LAST_ROWS + " rows" : " &middot; every row shown").append("<br>Saved as: ").append(html(r.savedTo)).append("</div><table><tr><th class=\"n\">#</th>");
        for (int c = 0; c < columns; c++) t.append("<th>").append(html(c < header.size() ? header.get(c) : "")).append("</th>");
        t.append("</tr>");
        for (int i = 1; i <= data; i++) {
            if (cut && i == EVIDENCE_FIRST_ROWS + 1) {
                t.append("<tr class=\"gap\"><td colspan=\"").append(columns + 1).append("\">... ").append(data - EVIDENCE_FIRST_ROWS - EVIDENCE_LAST_ROWS).append(" row(s) not shown (they are in the CSV file) ...</td></tr>");
                i = data - EVIDENCE_LAST_ROWS;
                continue;
            }
            List<String> row = rows.get(i);
            t.append("<tr><td class=\"n\">").append(i).append("</td>");
            for (int c = 0; c < columns; c++) t.append("<td>").append(html(c < row.size() ? row.get(c) : "")).append("</td>");
            t.append("</tr>");
        }
        if (data == 0) t.append("<tr class=\"gap\"><td colspan=\"").append(columns + 1).append("\">").append(empty ? "THE DOWNLOADED FILE IS EMPTY - no header line and no data rows (" + r.bytes + " bytes in all)" : "no data rows - only the header").append("</td></tr>");
        t.append("</table></body></html>");

        Page viewer = null;
        try {
            viewer = page.context().newPage();
            try { viewer.setViewportSize(1500, 900); } catch (Exception ignore) { }   // a fixed width, so the picture does not depend on the window (and the table is never cut at the right edge)
            viewer.setContent(t.toString());
            viewer.waitForTimeout(300);
            byte[] png = viewer.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(30000));
            if (pngFile != null) Files.write(pngFile, png);
            return png;
        } catch (Exception e) {
            problems.add("CSV picture: " + String.valueOf(e.getMessage()).split("\n")[0]);
            return null;
        } finally {
            if (viewer != null) { try { viewer.close(); } catch (Exception ignore) { } }
            try { page.bringToFront(); } catch (Exception ignore) { }
        }
    }

    /**
     * Click <b>Show Report</b> and wait (up to {@code waitMs}) for the file the console downloads; the file is saved into {@code dir} (created) as {@code <time>_<its name>} and read.
     * When the console answers with a toast ("No Data Available!") and no download follows, it stops waiting a few seconds after the toast and returns {@code downloaded=false} with the toast in {@code errorText}.
     */
    public DownloadResult showReportAndCaptureDownload(Path dir, int waitMs) {
        DownloadResult r = new DownloadResult();
        final AtomicReference<Download> got = new AtomicReference<>();
        final Consumer<Download> handler = got::set;
        page.onDownload(handler);
        boolean clicked;
        final long asked = System.currentTimeMillis();
        long secondsToDownload = 0;
        try {
            clicked = clickShowReport();
            long deadline = System.currentTimeMillis() + waitMs;
            while (clicked && got.get() == null && System.currentTimeMillis() < deadline) {
                // the console refuses a report with no data by a warning toast and downloads nothing: give a download 3 s after that, then stop waiting
                if (seenToasts().toLowerCase().contains("no data")) {
                    page.waitForTimeout(3000);
                    if (got.get() == null) break;
                }
                page.waitForTimeout(400);
            }
            secondsToDownload = Math.round((System.currentTimeMillis() - asked) / 1000.0);
        } finally {
            page.offDownload(handler);
        }
        Download d = got.get();
        if (d == null) {
            String seen = seenToasts();
            r.errorText = seen;
            r.diagnostics = !clicked ? "Show Report could not be clicked: " + problems
                    : "no file was downloaded" + (seen.isEmpty() ? " within " + (waitMs / 1000) + " s" : " - the screen said: \"" + seen + "\"");
            return r;
        }
        r.downloaded = true;
        r.url = String.valueOf(d.url());
        r.filename = d.suggestedFilename() == null ? "" : d.suggestedFilename();
        try {
            Files.createDirectories(dir);
            Path target = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "_" + (r.filename.isEmpty() ? "report" : r.filename).replaceAll("[^A-Za-z0-9._-]", "_"));
            byte[] data;
            String failure;
            final boolean excel = r.filename.toLowerCase().endsWith(".xlsx");
            if (patientDataMode || excel) {
                // PATIENT DATA: the raw download is never written to disk - it is read from Playwright's temporary copy, which is deleted at once; only the masked text is saved (below)
                try (java.io.InputStream in = d.createReadStream()) { data = in == null ? new byte[0] : in.readAllBytes(); }
                failure = d.failure();
                try { d.delete(); } catch (Exception ignore) { }
            } else {
                d.saveAs(target);
                failure = d.failure();
                data = Files.readAllBytes(target);
                r.savedTo = target.toAbsolutePath().toString();
            }
            r.failure = failure == null ? "" : failure;
            r.bytes = data.length;
            r.looksLikeZip = data.length > 3 && data[0] == 'P' && data[1] == 'K';
            if (r.looksLikeZip) {
                // EXCEL: read in memory; the raw file is never written to disk (it can hold passwords / bank numbers) - only its table is saved, as a .csv, and the private columns are hidden in that
                r.text = excelTableAsCsv(data);
                r.looksLikeZip = false;
                r.fromExcel = true;
                for (String line : r.text.split("\\r?\\n")) if (!line.trim().isEmpty()) r.lines.add(line);
                target = target.resolveSibling(target.getFileName().toString().replaceAll("(?i)\\.xlsx$", "") + ".csv");
                if (!patientDataMode) {
                    Files.write(target, ("\uFEFF" + r.text).getBytes(StandardCharsets.UTF_8));
                    r.savedTo = target.toAbsolutePath().toString();
                }
            } else {
                String t = new String(data, StandardCharsets.UTF_8);
                if (t.startsWith("﻿")) t = t.substring(1);
                r.text = t;
                for (String line : t.split("\\r?\\n")) if (!line.trim().isEmpty()) r.lines.add(line);
                String head = t.trim().toLowerCase();
                r.looksLikeHtml = head.startsWith("<!doctype") || head.startsWith("<html") || head.contains("server error in");
            }
            if (patientDataMode) {
                final String trimmed = r.text.trim().toLowerCase();
                if (r.looksLikeZip) {
                    r.failure = r.failure.isEmpty() ? "a zip container cannot be masked, so nothing was saved" : r.failure;
                } else if (trimmed.startsWith("<!doctype") || trimmed.startsWith("<html")) {
                    Files.write(target, data);   // a web page (an error), not patient data
                    r.savedTo = target.toAbsolutePath().toString();
                } else {
                    r.hidden = maskPatientData(r);   // r.text / r.lines are masked from here on
                    r.looksLikeHtml = false;
                    Files.write(target, ("﻿" + r.text).getBytes(StandardCharsets.UTF_8));
                    r.savedTo = target.toAbsolutePath().toString();
                }
            }
            r.diagnostics = "downloaded \"" + r.filename + "\" (" + r.bytes + " bytes, " + (r.fromExcel ? "Excel file, its table has " + r.lines.size() + " line(s) including the header" : r.lines.size() + " non-blank line(s)") + ") about " + secondsToDownload + " s after Show Report, from " + r.url
                    + (r.failure.isEmpty() ? "" : " - the download FAILED: " + r.failure);
        } catch (Exception e) {
            if (patientDataMode || r.looksLikeZip) { r.text = ""; r.lines = new ArrayList<>(); r.savedTo = ""; r.hidden = new ArrayList<>(); }   // fail closed: no patient data is kept
            r.diagnostics = "a file \"" + r.filename + "\" was downloaded but could not be saved / read: " + String.valueOf(e.getMessage()).split("\n")[0];
            r.failure = r.failure.isEmpty() ? "could not be saved" : r.failure;
        }
        return r;
    }

    // ---- Excel ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

    /**
     * The report table of an exported .xlsx as CSV text: its column-header row and the records under it. Left out: the letterhead, title and "Location :" lines above the header and the "Printed By" / "Printed Date" lines below
     * the records, so a report without records is only a header line. The header is the last frozen row of the sheet (pane ySplit), else the first row with two or more filled cells. The Master Data Audit Trail
     * (header "Sr No") keeps its title line and the lines after it, as its CSV had.
     */
    static String excelTableAsCsv(byte[] xlsx) throws Exception {
        javax.xml.stream.XMLInputFactory f = javax.xml.stream.XMLInputFactory.newInstance();
        f.setProperty(javax.xml.stream.XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(javax.xml.stream.XMLInputFactory.IS_COALESCING, true);
        List<String> shared = new ArrayList<>();
        try (java.io.InputStream in = zipEntry(xlsx, "xl/sharedStrings.xml")) {
            if (in != null) {
                StringBuilder t = new StringBuilder();
                for (javax.xml.stream.XMLStreamReader x = f.createXMLStreamReader(in, "UTF-8"); x.hasNext(); ) {
                    int e = x.next();
                    if (e == 1 && x.getLocalName().equals("si")) t.setLength(0);
                    else if (e == 1 && x.getLocalName().equals("t")) t.append(x.getElementText());
                    else if (e == 2 && x.getLocalName().equals("si")) shared.add(t.toString());
                }
            }
        }
        int frozen = 0, rowNo = 0, column = 0;
        String type = "";
        StringBuilder value = new StringBuilder();
        List<String> row = new ArrayList<>();
        List<List<String>> above = new ArrayList<>(), table = new ArrayList<>();   // above = the filled rows before the header
        int width = 0;
        try (java.io.InputStream in = zipEntry(xlsx, "xl/worksheets/sheet1.xml")) {
            if (in == null) throw new java.io.IOException("the Excel file has no sheet1");
            for (javax.xml.stream.XMLStreamReader x = f.createXMLStreamReader(in, "UTF-8"); x.hasNext(); ) {
                int e = x.next();
                if (e == 1) {
                    String n = x.getLocalName();
                    if (n.equals("pane") && x.getAttributeValue(null, "ySplit") != null) frozen = (int) Double.parseDouble(x.getAttributeValue(null, "ySplit"));
                    else if (n.equals("row")) { rowNo = x.getAttributeValue(null, "r") == null ? rowNo + 1 : Integer.parseInt(x.getAttributeValue(null, "r")); row = new ArrayList<>(); column = 0; }
                    else if (n.equals("c")) {
                        String ref = x.getAttributeValue(null, "r");
                        if (ref != null) { column = 0; for (char ch : ref.toCharArray()) if (Character.isLetter(ch)) column = column * 26 + (Character.toUpperCase(ch) - 'A' + 1); } else column++;
                        type = String.valueOf(x.getAttributeValue(null, "t"));
                        value.setLength(0);
                    } else if (n.equals("t") || n.equals("v")) value.append(x.getElementText());
                } else if (e == 2 && x.getLocalName().equals("c")) {
                    String v = type.equals("s") && value.length() > 0 ? shared.get(Integer.parseInt(value.toString().trim())) : value.toString();
                    if (!v.trim().isEmpty()) { while (row.size() < column) row.add(""); row.set(column - 1, v); }
                } else if (e == 2 && x.getLocalName().equals("row")) {
                    final long filled = row.stream().filter(v -> !v.trim().isEmpty()).count();
                    if (filled == 0) continue;
                    if (table.isEmpty()) {
                        if (frozen > 0 ? rowNo == frozen : filled >= 2) { width = row.size(); table.add(row); } else above.add(row);
                        continue;
                    }
                    final String only = filled == 1 ? String.join("", row).trim().toLowerCase() : "";
                    if (only.startsWith("printed by") || only.startsWith("printed date") || only.matches("no (data|records?)\\b.*")) continue;   // not a record
                    while (row.size() < width) row.add("");
                    table.add(row);
                }
            }
        }
        StringBuilder out = new StringBuilder();
        if (!table.isEmpty() && table.get(0).get(0).trim().equalsIgnoreCase("Sr No")) {
            boolean title = false;
            for (List<String> a : above) { title |= String.join(" ", a).toLowerCase().contains("audit trail"); if (title) csvLine(out, a); }
        }
        for (List<String> t : table) csvLine(out, t);
        return out.toString();
    }

    private static java.io.InputStream zipEntry(byte[] zip, String name) throws java.io.IOException {
        java.util.zip.ZipInputStream z = new java.util.zip.ZipInputStream(new java.io.ByteArrayInputStream(zip));
        for (java.util.zip.ZipEntry e = z.getNextEntry(); e != null; e = z.getNextEntry()) if (e.getName().equals(name)) return z;
        return null;
    }

    // ---- private data -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------

    /** What a hidden cell shows in the saved copy, the report and the evidence picture. */
    public static final String HIDDEN = "[hidden]";

    /** A column name (lower case, letters and digits only) that shows a file holds private data: passwords, bank or tax numbers, identity numbers, birth dates, phone numbers, e-mail addresses. */
    private static final Pattern PRIVATE_COLUMN = Pattern.compile(
            "password|passwd|^pwd$|bankaccount|bankacc(ount)?no|^accountno$|identification(number|no|nmber)|^ic(no|number)$|nric|passport|birthdate|dateofbirth|^dob$|mobile|telephone|^(home|office|res|company|primary|contact)?tel(no|number)?\\d*$|^phone$|phone(no|number)|^contactno$|email|^tin(no|number)$|taxidentification");

    /** Further personal columns, hidden only in a file that also has one of the above (the Nationality master list is not private data; a doctor's nationality is). */
    private static final Pattern PERSONAL_COLUMN = Pattern.compile("loginname|username|maritalstatus|nationality|^gender$|^sex$|address|postcode|postalcode|zipcode|contactperson|fax|tourismtax|sstregist|^nmc$|^nsr$");

    /**
     * Hides private data BEFORE anything else is written from a downloaded report. When the header has a private column, every filled cell of the private and personal columns becomes {@value #HIDDEN} - in {@code r.text} /
     * {@code r.lines} (what the HTML report and the evidence picture are made from) and in the saved copy of the file. The number of rows and columns, and which cells are blank, stay as downloaded. A row whose column
     * count differs from the header's keeps only its first cell (a private value could sit in any of the others). If the saved copy cannot be rewritten it is removed, so that no unhidden copy stays behind.
     *
     * @return the names of the hidden columns; empty = nothing private, and the file stays exactly as downloaded
     */
    public List<String> hidePrivateColumns(DownloadResult r) {
        List<String> hidden = new ArrayList<>();
        if (r == null || !r.downloaded || r.looksLikeZip) return hidden;
        List<List<String>> rows = parseCsv(r.text);
        if (rows.isEmpty()) return hidden;
        List<String> header = rows.get(0);
        if (header.stream().noneMatch(h -> PRIVATE_COLUMN.matcher(columnKey(h)).find())) return hidden;
        List<Integer> columns = new ArrayList<>();
        for (int c = 0; c < header.size(); c++) {
            String key = columnKey(header.get(c));
            if (PRIVATE_COLUMN.matcher(key).find() || PERSONAL_COLUMN.matcher(key).find()) { columns.add(c); hidden.add(header.get(c).trim()); }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            List<String> row = new ArrayList<>(rows.get(i));
            if (i > 0 && row.size() != header.size()) for (int c = 1; c < row.size(); c++) { if (!row.get(c).trim().isEmpty()) row.set(c, HIDDEN); }
            else if (i > 0) for (int c : columns) { if (!row.get(c).trim().isEmpty()) row.set(c, HIDDEN); }
            for (int c = 0; c < row.size(); c++) {
                String v = row.get(c);
                if (c > 0) out.append(',');
                out.append(v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r") ? "\"" + v.replace("\"", "\"\"") + "\"" : v);
            }
            out.append("\r\n");
        }
        r.text = out.toString();
        r.lines = new ArrayList<>();
        for (String line : r.text.split("\\r?\\n")) if (!line.trim().isEmpty()) r.lines.add(line);
        if (!r.savedTo.isEmpty()) {
            Path saved = Paths.get(r.savedTo);
            try {
                Files.write(saved, ("﻿" + r.text).getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                try { Files.deleteIfExists(saved); } catch (Exception ignore) { }
                problems.add("the copy with the private data hidden could not be written, so no copy was kept: " + String.valueOf(e.getMessage()).split("\n")[0]);
                r.savedTo = "";
            }
        }
        return hidden;
    }

    /**
     * Patient-data masking, done on {@code r.text} / {@code r.lines} in memory (nothing is written here). The header line stays as downloaded; in every record EVERY filled cell becomes {@value #HIDDEN} except in the
     * {@link #PATIENT_DATA_VISIBLE} columns. A record whose field count differs from the header's (a stray line break or quote could have split a value) is replaced by one {@value #HIDDEN} cell. The number of records and
     * which cells are blank stay as downloaded, so counts and "how many have an e-mail" style checks still work. The rule needs no knowledge of the layout, so a new column is hidden too.
     *
     * @return the names of the hidden columns
     */
    public static List<String> maskPatientData(DownloadResult r) {
        List<String> hidden = new ArrayList<>();
        List<List<String>> rows = parseCsv(r.text);
        if (rows.isEmpty()) return hidden;
        final List<String> header = rows.get(0);
        final boolean[] keep = new boolean[header.size()];
        for (int c = 0; c < header.size(); c++) {
            keep[c] = PATIENT_DATA_VISIBLE.matcher(columnKey(header.get(c))).find();
            if (!keep[c]) hidden.add(header.get(c).trim());
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < rows.size(); i++) {
            List<String> row = new ArrayList<>(rows.get(i));
            if (i > 0) {
                if (row.size() != header.size()) {
                    row = new ArrayList<>();
                    row.add(HIDDEN);
                } else {
                    for (int c = 0; c < row.size(); c++) if (!keep[c] && !row.get(c).trim().isEmpty()) row.set(c, HIDDEN);
                }
            }
            csvLine(out, row);
        }
        r.text = out.toString();
        r.lines = new ArrayList<>();
        for (String line : r.text.split("\\r?\\n")) if (!line.trim().isEmpty()) r.lines.add(line);
        return hidden;
    }

    // ---- Master Data Audit Trail: a title line and an info line above the column header, and patient data inside the rows ------------------------------------------------------------------------------

    /**
     * Field names whose old / new values are personal data: patient identity and contact details, addresses, bank and tax numbers, names of people, passwords, the person who created or approved a record.
     * Their values are hidden wherever they occur in the audit trail.
     */
    private static final Pattern AUDIT_SENSITIVE_FIELD = Pattern.compile(
            "pass(word|wd)?\\b|pwd|secret|token|bank|account\\s*n|acct|iban|nric|\\bic\\s*(no|number|card)|national\\s*id|passport|mobile|phone|\\btel\\b|telephone|e-?mail|address|postcode|postal|birth|\\bdob\\b|\\btin\\b|tax\\s*id|identification|salary"
                    + "|(credit|debit|ic|id)\\s*card|card\\s*(no|number)|(first|last|middle|full|patient|sur|given)\\s*name|(approved|created|updated|modified|changed|added)\\s*by", Pattern.CASE_INSENSITIVE);

    /** The index of the column-header row of an audit-trail file (first cell "Sr No", at least 8 cells) among its first rows, or -1. The file starts with a title line and an info line (date range, location). */
    public static int auditHeaderRow(List<List<String>> rows) {
        for (int i = 0; i < Math.min(rows.size(), 12); i++) {
            List<String> r = rows.get(i);
            if (r.size() >= 8 && r.get(0).replace("﻿", "").trim().equalsIgnoreCase("Sr No")) return i;
        }
        return -1;
    }

    private static int auditColumn(List<String> header, String name) {
        for (int i = 0; i < header.size(); i++) if (columnKey(header.get(i)).equals(columnKey(name))) return i;
        return -1;
    }

    private static void csvLine(StringBuilder out, List<String> row) {
        for (int c = 0; c < row.size(); c++) {
            String v = row.get(c);
            if (c > 0) out.append(',');
            out.append(v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r") ? "\"" + v.replace("\"", "\"\"") + "\"" : v);
        }
        out.append("\r\n");
    }

    /**
     * Hides the private data of a downloaded <b>Master Data Audit Trail</b> BEFORE anything else is written from it. The audit trail lists who changed which master record and the old and new values, and it includes the
     * <b>Patient Demographic</b> master: names, identity numbers, birth dates, phone numbers, e-mail addresses and addresses of patients, and the staff names of the users who made the changes. So, in {@code r.text} /
     * {@code r.lines} and in the saved copy: every filled <b>User Name</b> becomes {@value #HIDDEN}; on a row of a Patient master the <b>Code</b> (the patient's number), <b>Old Value</b> and <b>New Value</b> do too; on any other row
     * the old / new values are hidden when the <b>Field Name</b> is personal ({@code AUDIT_SENSITIVE_FIELD}). The title and info lines, the header and every other cell stay as downloaded, and so do the number of rows and which cells
     * are blank. When the layout is not the expected one, every cell after the first of each row below the title is hidden; when anything goes wrong the saved copy is removed and the text emptied (nothing unhidden stays behind).
     *
     * @return what was hidden, in words; empty = nothing to hide
     */
    public List<String> hideAuditTrailPrivate(DownloadResult r) {
        List<String> hidden = new ArrayList<>();
        if (r == null || !r.downloaded || r.looksLikeZip) return hidden;
        try {
            List<List<String>> rows = parseCsv(r.text);
            if (rows.isEmpty()) return hidden;
            final int h = auditHeaderRow(rows);
            final List<String> head = h >= 0 ? rows.get(h) : new ArrayList<>();
            final int cType = auditColumn(head, "Master Type"), cCode = auditColumn(head, "Code"), cField = auditColumn(head, "Field Name"), cOld = auditColumn(head, "Old Value"), cNew = auditColumn(head, "New Value"), cUser = auditColumn(head, "User Name");
            final boolean known = h >= 0 && cType >= 0 && cCode >= 0 && cField >= 0 && cOld >= 0 && cNew >= 0 && cUser >= 0;
            int users = 0, patient = 0, fields = 0, other = 0;
            StringBuilder out = new StringBuilder();
            for (int i = 0; i < rows.size(); i++) {
                List<String> row = new ArrayList<>(rows.get(i));
                if (!known) {
                    if (i > 0) for (int c = 1; c < row.size(); c++) { if (!row.get(c).trim().isEmpty()) { row.set(c, HIDDEN); other++; } }
                } else if (i > h) {
                    if (row.size() != head.size()) {
                        for (int c = 1; c < row.size(); c++) { if (!row.get(c).trim().isEmpty()) { row.set(c, HIDDEN); other++; } }
                    } else {
                        if (!row.get(cUser).trim().isEmpty()) { row.set(cUser, HIDDEN); users++; }
                        if (row.get(cType).toLowerCase().contains("patient")) {
                            for (int c : new int[]{cCode, cOld, cNew}) { if (!row.get(c).trim().isEmpty()) row.set(c, HIDDEN); }
                            patient++;
                        } else if (AUDIT_SENSITIVE_FIELD.matcher(row.get(cField)).find()) {
                            for (int c : new int[]{cOld, cNew}) { if (!row.get(c).trim().isEmpty()) row.set(c, HIDDEN); }
                            fields++;
                        }
                    }
                }
                csvLine(out, row);
            }
            if (!known) hidden.add("LAYOUT NOT RECOGNISED - every cell after the first of each row below the title (" + other + " cell(s))");
            else {
                if (users > 0) hidden.add("User Name (" + users + " row(s))");
                if (patient > 0) hidden.add("Code, Old Value and New Value of " + patient + " Patient Demographic row(s)");
                if (fields > 0) hidden.add("Old Value and New Value of " + fields + " other row(s) whose Field Name is personal (contact, identity, name, address, ...)");
                if (other > 0) hidden.add(other + " cell(s) of rows with an unexpected column count");
            }
            r.text = out.toString();
            r.lines = new ArrayList<>();
            for (String line : r.text.split("\\r?\\n")) if (!line.trim().isEmpty()) r.lines.add(line);
            if (!r.savedTo.isEmpty()) Files.write(Paths.get(r.savedTo), ("﻿" + r.text).getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            r.text = "";
            r.lines = new ArrayList<>();
            if (!r.savedTo.isEmpty()) { try { Files.deleteIfExists(Paths.get(r.savedTo)); } catch (Exception ignore) { } r.savedTo = ""; }
            problems.add("the audit trail's private data could not be hidden, so the file was not kept: " + String.valueOf(e.getMessage()).split("\n")[0]);
            hidden.add("NOT HIDDEN - THE FILE WAS DROPPED");
        }
        return hidden;
    }

    /** A copy of an audit-trail result whose text starts at the column-header line (the title and info lines left out), so the evidence picture is a table with the real column names. */
    public DownloadResult auditTableView(DownloadResult r) {
        DownloadResult v = new DownloadResult();
        v.downloaded = r.downloaded; v.filename = r.filename; v.url = r.url; v.savedTo = r.savedTo; v.bytes = r.bytes; v.failure = r.failure;
        v.looksLikeHtml = r.looksLikeHtml; v.looksLikeZip = r.looksLikeZip; v.diagnostics = r.diagnostics; v.errorText = r.errorText;
        List<List<String>> rows = parseCsv(r.text);
        int h = auditHeaderRow(rows);
        if (h <= 0) { v.text = r.text; v.lines = new ArrayList<>(r.lines); return v; }
        StringBuilder out = new StringBuilder();
        for (int i = h; i < rows.size(); i++) csvLine(out, rows.get(i));
        v.text = out.toString();
        for (String line : v.text.split("\\r?\\n")) if (!line.trim().isEmpty()) v.lines.add(line);
        return v;
    }

    private static String columnKey(String header) {
        return header.toLowerCase().replaceAll("[^a-z0-9]", "");
    }
}
