package com.kpj.tests.Billing_page.PaymentSettlement;

import com.kpj.core.DevHisBase;
import com.kpj.pages.LoginPage;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.CSV_HEADER;
import static com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.csvRow;

// The page object is also named PaymentExportImport - referenced by its fully-qualified name.

/**
 * Billing &gt; Payment Settlement &gt; <b>Payment Export Import Settlement</b> - FULL end-to-end test (not read-only).
 *
 * <p>&#9888; <b>WRITES REAL DATA on every run</b> (unless {@code -Dpei.write=off}): the last scenario imports one row and clicks
 * Save, settling <b>RM 1.00</b> of the first open bill of payor {@code pei.payor}. RM 1.00 a run keeps the payor's bills usable for
 * many runs.</p>
 *
 * <p>Covered, each its own report row: open; drop-downs; Display without Payor / without Pay Mode; a payor with no bills; a
 * payor with bills (grid and values); Save state right after Display; Save with nothing filled; Export to Excel (file name, columns, rows); the grid
 * after Export; Import without a file, the exported file unchanged, a .txt file, wrong payor, wrong date format, amount above
 * the receipt, amount above the balance, negative amount, balance raised in the file, unknown invoice, another patient's bill,
 * the same invoice twice, a future date, a valid row; Save (real) and the bill balance afterwards.</p>
 *
 * <p>Known application defects this test is expected to report (seen live on 08/12/2026, build v2026.12.07.637):</p>
 * <ol>
 *   <li>Import checks the file only against itself: a raised "Bill Balance Before Settlement", an unknown invoice, another
 *       patient's bill and the same invoice twice are all "Successfully imported".</li>
 *   <li>Export to Excel blanks the grid: Self Pay, Self Balance, Receipt Amount, Amount to be settled and PaymodeId go empty.</li>
 *   <li>Save is enabled straight after Display, with no date, bank transaction no. or amount on any bill.</li>
 *   <li>Save with nothing filled shows "Payment Export Import done successfully" while the server answers "Something Going Wrong"
 *       (ResponseId 0) - scenario "Save with nothing filled" (rechecked 08/12/2026).</li>
 *   <li>An amount above the bill balance is refused with the wrong message "Payment No. mismatched with the Receipt Amount."</li>
 *   <li>Seen live, not automated (it would add junk data every run): an imported unknown invoice (XYZ999) is also SAVED -
 *       "Company Payment Settlement Saved Successfully", ResponseId 1.</li>
 * </ol>
 *
 * <p>Data (override with -D): {@code pei.payor} AIA BHD. (INDIVIDUAL), {@code pei.emptyPayor} MALAYAN RACING ASSOCIATION,
 * {@code pei.paymode} AMEX - HSBC, {@code pei.otherPayor} PRUDENTIAL ASSURANCE MALAYSIA BERHAD, {@code pei.otherBill}
 * OPB000000486 (a self-pay bill not owed by the payor), {@code pei.write} on/off.</p>
 *
 * <pre>
 *   mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentSettlement.PaymentExportImport" -Ddevhis.postrun=off
 *   report: test-output/reports/Billing_PaymentExportImport.html
 * </pre>
 */
public class PaymentExportImport extends DevHisBase {

    private static final String PAYOR = System.getProperty("pei.payor", "AIA BHD. (INDIVIDUAL)");
    private static final String EMPTY_PAYOR = System.getProperty("pei.emptyPayor", "MALAYAN RACING ASSOCIATION");
    private static final String OTHER_PAYOR = System.getProperty("pei.otherPayor", "PRUDENTIAL ASSURANCE MALAYSIA BERHAD");
    private static final String PAYMODE = System.getProperty("pei.paymode", "AMEX - HSBC");
    private static final String OTHER_BILL = System.getProperty("pei.otherBill", "OPB000000486");
    private static final String UNKNOWN_BILL = "XYZ999";
    private static final boolean WRITE = !"off".equalsIgnoreCase(System.getProperty("pei.write", "on"));

    private static final List<String> GRID_COLUMNS = List.of("Payor Name", "Date", "Bank Transaction No.", "Receipt Amount", "Invoice No",
            "Total Bill Amount", "Self Pay", "Payor Pay", "Self Balance", "Bill Balance Before Settlement", "Amount to be settled", "Pay Mode", "Remark");

    private static final String APP_DEFECT = "FAILURE REASON - APPLICATION DEFECT: ";
    private static final String AUTOMATION = "FAILURE REASON - AUTOMATION / LOCATOR FAILURE: ";

    private com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport pe;
    private int pass, fail, skipped, blocked;
    private final String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss"));
    private final String today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    private final String nextYear = java.time.LocalDate.now().plusYears(1).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
    private final String isoToday = java.time.LocalDate.now().toString();
    private String savedSummary = "not run";

    public PaymentExportImport() { super("Billing_PaymentExportImport"); }

    public static void main(String[] args) {
        PaymentExportImport t = new PaymentExportImport();
        try { t.run(); } finally { t.stop(); }
    }

    @org.junit.jupiter.api.Test
    void execute() { try { run(); } finally { stop(); } }

    // ---- plumbing ------------------------------------------------------------------------------------------------------------

    private interface Check { String[] run() throws Exception; }

    private void scenario(String name, String steps, String expected, Check c) {
        long t0 = System.currentTimeMillis();
        String status, actual;
        try {
            String[] r = c.run();
            status = r[0];
            actual = r[1];
        } catch (Throwable e) {
            status = "FAIL";
            actual = AUTOMATION + "exception - " + String.valueOf(e.getMessage()).split("\\R")[0];
        }
        actual += " | duration " + String.format("%.1f", (System.currentTimeMillis() - t0) / 1000.0) + " s";
        step(page, name, "Steps: " + steps, expected, actual, status);
        switch (status) {
            case "PASS": pass++; break;
            case "SKIPPED": skipped++; break;
            case "BLOCKED": blocked++; break;
            default: fail++;
        }
    }

    private static String[] passed(String a) { return new String[]{"PASS", a}; }
    private static String[] defect(String a) { return new String[]{"FAIL", APP_DEFECT + a}; }
    private static String[] automation(String a) { return new String[]{"FAIL", AUTOMATION + a}; }
    private static String[] blocked(String a) { return new String[]{"BLOCKED", "BLOCKED: " + a}; }

    private String[] fresh() {
        return pe.reopen() ? null : automation("Payment Export Import Settlement did not open (at " + page.url() + ")");
    }

    /** Fresh screen with {@code payor} + {@link #PAYMODE} chosen; null = ready. */
    private String[] chosen(String payor) {
        String[] f = fresh();
        if (f != null) return f;
        if (pe.choose(pe.PAYOR, payor).isEmpty()) return blocked("payor '" + payor + "' not offered");
        if (pe.choose(pe.PAYMODE, PAYMODE).isEmpty()) return blocked("pay mode '" + PAYMODE + "' not offered");
        return null;
    }

    /** Fresh screen, {@link #PAYOR} displayed with at least one bill; null = ready. */
    private String[] displayed() {
        String[] f = chosen(PAYOR);
        if (f != null) return f;
        int st = pe.display();
        if (st == 0) return automation("Display sent no bill fetch (messages " + pe.alerts() + ")");
        if (st != 200) return defect("the bill fetch answered HTTP " + st);
        if (pe.bills().isEmpty()) return blocked("payor " + PAYOR + " has no open bill (messages " + pe.alerts() + ")");
        return null;
    }

    /** First listed bill with a balance of at least RM 1.00. */
    private Map<String, String> openBill() {
        for (Map<String, String> b : pe.bills()) if (amount(b.get("balance")) >= 1.0) return b;
        return null;
    }

    private String file(String... rows) { return CSV_HEADER + "\n" + String.join("\n", rows); }

    /** A filled import row for bill {@code b}: today's date, a Maybank-style transaction no., receipt = settle = {@code amt}. */
    private String row(Map<String, String> b, String amt, String tag) {
        return csvRow(PAYOR, today, "MBB" + stamp + tag, amt, b.get("invoice"), money(b.get("total")), money(b.get("balance")), amt, PAYMODE, "Auto test " + stamp);
    }

    /**
     * Display, then import {@code content}. {@code shouldReject}: the file must be refused (no row loaded, Save stays disabled).
     * {@code expectedMsg}: a part of the message the screen should show (null = any).
     */
    private String[] importCase(String content, boolean shouldReject, String expectedMsg, String what) {
        String[] d = displayed();
        if (d != null) return d;
        List<String> msg = pe.importFile("import_" + stamp + ".csv", content);
        List<Map<String, String>> rows = pe.bills();
        boolean loaded = msg.toString().toLowerCase().contains("successfully imported");
        String seen = "messages " + msg + "; grid " + rows.size() + " row(s); Save " + (pe.saveEnabled() ? "enabled" : "disabled");
        if (shouldReject) {
            if (loaded) return defect(what + " was accepted - " + seen);
            if (expectedMsg != null && !msg.toString().toLowerCase().contains(expectedMsg.toLowerCase())) return defect("refused but the message is not '" + expectedMsg + "' - " + seen);
            return passed(seen);
        }
        return loaded ? passed(seen) : defect(what + " was not imported - " + seen);
    }

    // ---- body ---------------------------------------------------------------------------------------------------------------

    @Override
    protected void body() {
        meta("Billing - Payment Export Import Settlement (full, writes real data)", "Billing > Payment Settlement > Payment Export Import Settlement",
                (WRITE ? "&#9888; The last scenario SAVES a real RM 1.00 settlement on the first open bill of " + PAYOR + ". "
                       : "Save scenario SKIPPED (-Dpei.write=off). ")
                        + "APPLICATION DEFECT = the screen is wrong; AUTOMATION / LOCATOR FAILURE = the script could not drive it; BLOCKED = test data missing.");

        String user = cfgValue("devhis.user", "DEVHIS_USER"), pwd = cfgValue("devhis.pass", "DEVHIS_PASS");
        if (user.isEmpty() || pwd.isEmpty()) {
            step("Credentials", "DEVHIS_USER / DEVHIS_PASS (or -Ddevhis.user / -Ddevhis.pass)", "Credentials supplied by the environment",
                    "Not set - nothing was run (no built-in account is used)", "BLOCKED");
            addSummary("Scenarios", "not run - credentials missing");
            return;
        }

        pe = new com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport(page);
        pe.installMonitors();
        new LoginPage(page).login(BASE, user, pwd);
        step("Login", user + " login (existing LoginPage)", "Authenticated", "Logged in at " + page.url(), "PASS");

        openScreen();
        dropDowns();
        displayWithoutPayor();
        displayWithoutPaymode();
        displayPayorWithoutBills();
        displayPayorWithBills();
        saveStateAfterDisplay();
        saveWithNothingFilled();
        exportToExcel();
        gridAfterExport();
        importWithoutFile();
        importExportedFileUnchanged();
        importTextFile();
        importWrongPayor();
        importWrongDateFormat();
        importAmountAboveReceipt();
        importAmountAboveBalance();
        importNegativeAmount();
        importRaisedBalance();
        importUnknownInvoice();
        importOtherPatientBill();
        importSameInvoiceTwice();
        importFutureDate();
        importValidRow();
        saveSettlement();

        addSummary("Mode", WRITE ? "FULL - a real RM 1.00 settlement is saved" : "no save (-Dpei.write=off)");
        addSummary("Payor / pay mode", PAYOR + " / " + PAYMODE);
        addSummary("Settlement saved", savedSummary);
        addSummary("Scenarios", (pass + fail + skipped + blocked) + " - PASS " + pass + " / FAIL " + fail + " / BLOCKED " + blocked + " / SKIPPED " + skipped);
        addSummary("Save calls sent", pe.writeCalls.isEmpty() ? "none" : String.join(" ; ", pe.writeCalls));
        addSummary("Failed API responses", pe.apiFailures.isEmpty() ? "none" : String.join(" ; ", pe.apiFailures));
        addSummary("Console errors", pe.consoleErrors.isEmpty() ? "none" : String.join(" ; ", pe.consoleErrors));
    }

    // ---- screen, drop-downs, Display ----------------------------------------------------------------------------------------

    private void openScreen() {
        scenario("Open Payment Export Import Settlement", "Billing > Payment Settlement > Payment Export Import Settlement (sidebar)",
                "Heading 'PAYMENT EXPORT IMPORT SETTLEMENT'; Display, Export to Excel, Import From Excel and Save shown",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    String h = pe.headerText();
                    boolean buttons = pe.isVisible(pe.DISPLAY) && pe.isVisible(pe.EXPORT) && pe.isVisible(pe.IMPORT) && pe.isVisible(pe.SAVE);
                    String seen = "heading '" + h + "'; buttons " + (buttons ? "shown" : "missing");
                    return h.toUpperCase().contains("PAYMENT EXPORT IMPORT SETTLEMENT") && buttons ? passed(seen) : defect(seen);
                });
    }

    private void dropDowns() {
        scenario("Drop-downs load", "Fresh screen; open Payor, Pay Mode and Cash Counter",
                "Payor lists the payors, Pay Mode lists the pay modes, Cash Counter lists the counters (one chosen by default)",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    List<String> payors = pe.options(pe.PAYOR), modes = pe.options(pe.PAYMODE), counters = pe.options(pe.COUNTER);
                    String counter = pe.selectedText(pe.COUNTER);
                    String seen = payors.size() + " payors (" + (payors.contains(PAYOR) ? PAYOR + " offered" : PAYOR + " NOT offered") + "); pay modes " + modes
                            + "; " + counters.size() + " counters, default '" + counter + "'";
                    boolean ok = payors.size() > 1 && !modes.isEmpty() && !counters.isEmpty();
                    return ok ? passed(seen) : defect("a drop-down is empty - " + seen);
                });
    }

    private void displayWithoutPayor() {
        scenario("Display without Payor", "Fresh screen; Pay Mode " + PAYMODE + "; no Payor; Display", "'Please Select The Payor' message; no bill listed",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pe.choose(pe.PAYMODE, PAYMODE);
                    int st = pe.display();
                    String seen = "messages " + pe.alerts() + "; bill fetch " + (st == 0 ? "not sent" : "sent") + "; bills " + pe.bills().size();
                    return pe.alerts().toString().toLowerCase().contains("payor") && pe.bills().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void displayWithoutPaymode() {
        scenario("Display without Pay Mode", "Fresh screen; Payor " + PAYOR + "; no Pay Mode; Display", "'Please Select Paymode' message; no bill listed",
                () -> {
                    String[] f = fresh();
                    if (f != null) return f;
                    pe.choose(pe.PAYOR, PAYOR);
                    int st = pe.display();
                    String seen = "messages " + pe.alerts() + "; bill fetch " + (st == 0 ? "not sent" : "sent") + "; bills " + pe.bills().size();
                    return pe.alerts().toString().toLowerCase().contains("paymode") && pe.bills().isEmpty() ? passed(seen) : defect(seen);
                });
    }

    private void displayPayorWithoutBills() {
        scenario("Display a payor with no open bill", "Payor " + EMPTY_PAYOR + "; Pay Mode " + PAYMODE + "; Display", "'No records found'; empty grid",
                () -> {
                    String[] f = chosen(EMPTY_PAYOR);
                    if (f != null) return f;
                    pe.display();
                    if (!pe.bills().isEmpty()) return blocked(EMPTY_PAYOR + " now has " + pe.bills().size() + " open bill(s) - pick another with -Dpei.emptyPayor");
                    return pe.alerts().toString().toLowerCase().contains("no records") ? passed("messages " + pe.alerts())
                            : defect("empty grid with no message - messages " + pe.alerts());
                });
    }

    private void displayPayorWithBills() {
        scenario("Display a payor with bills", "Payor " + PAYOR + "; Pay Mode " + PAYMODE + "; Display",
                "The payor's open bills are listed with the grid columns; each has a balance above 0 and Pay Mode " + PAYMODE,
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    List<Map<String, String>> bills = pe.bills();
                    List<String> cols = pe.gridHeaders();
                    List<String> missing = new ArrayList<>(GRID_COLUMNS);
                    missing.removeAll(cols);
                    List<String> wrong = new ArrayList<>();
                    for (Map<String, String> b : bills) {
                        if (!(amount(b.get("balance")) > 0)) wrong.add(b.get("invoice") + " balance " + b.get("balance"));
                        if (!PAYMODE.equals(b.get("paymode"))) wrong.add(b.get("invoice") + " pay mode '" + b.get("paymode") + "'");
                        if (!PAYOR.equals(b.get("payor"))) wrong.add(b.get("invoice") + " payor '" + b.get("payor") + "'");
                    }
                    String seen = bills.size() + " bill(s), first " + bills.get(0).get("invoice") + " balance RM " + bills.get(0).get("balance") + "; columns " + cols;
                    if (!missing.isEmpty()) return defect("columns missing " + missing + " - " + seen);
                    return wrong.isEmpty() ? passed(seen) : defect(wrong.size() + " wrong row(s) " + wrong.subList(0, Math.min(5, wrong.size())) + " - " + seen);
                });
    }

    private void saveStateAfterDisplay() {
        scenario("Save right after Display", "Payor " + PAYOR + "; Display; read Save (NOT clicked)",
                "Save stays disabled until a file with date, bank transaction no. and amounts is imported",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    long noAmount = pe.bills().stream().filter(b -> !(amount(b.get("settle")) > 0)).count();
                    String seen = pe.bills().size() + " bill(s), " + noAmount + " with no amount to settle, no date and no bank transaction no.";
                    return pe.saveEnabled() ? defect("Save is enabled - it would post every listed bill as a settlement (" + seen + "); not clicked")
                            : passed("Save disabled - " + seen);
                });
    }

    private void saveWithNothingFilled() {
        scenario("Save with nothing filled", "Payor " + PAYOR + "; Display; click Save with no date, bank transaction no. or amount on any bill",
                "Refused with a message (nothing to settle); never 'done successfully' when the server did not save",
                () -> {
                    if (!WRITE) return new String[]{"SKIPPED", "SKIPPED - run with -Dpei.write=off (Save not clicked)"};
                    String[] d = displayed();
                    if (d != null) return d;
                    int listed = pe.bills().size();
                    com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Outcome o = pe.save();
                    java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"Message\"\\s*:\\s*\"([^\"]*)\"").matcher(o.body);
                    String server = m.find() ? m.group(1) : "";
                    boolean uiSuccess = o.alerts.toString().toLowerCase().contains("successfully");
                    boolean serverSaved = server.toLowerCase().contains("success");
                    String seen = listed + " bill(s) listed, none filled; Save -> " + o + (server.isEmpty() ? "" : "; server message '" + server + "'");
                    if (uiSuccess && o.sent() && !serverSaved) return defect("the screen shows success but the server did not save - " + seen);
                    if (uiSuccess) return defect("an empty settlement was accepted - " + seen);
                    return o.alerts.isEmpty() ? defect("no message - " + seen) : passed(seen);
                });
    }

    // ---- Export ---------------------------------------------------------------------------------------------------------------

    private void exportToExcel() {
        scenario("Export to Excel", "Payor " + PAYOR + "; Display; Export to Excel; open the downloaded file",
                "A PaymentExportImport_<date>_<time>.csv with the import columns and one line per listed bill",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    List<Map<String, String>> bills = pe.bills();
                    com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Export e = pe.export();
                    if (!e.error.isEmpty()) return defect("no file downloaded - " + e.error);
                    String[] lines = e.text.trim().split("\\R");
                    List<String> missingBills = new ArrayList<>();
                    for (Map<String, String> b : bills) if (!e.text.contains(b.get("invoice"))) missingBills.add(b.get("invoice"));
                    String seen = "file " + e.fileName + "; header '" + lines[0] + "'; " + (lines.length - 1) + " line(s) for " + bills.size() + " bill(s)";
                    if (!e.fileName.matches("PaymentExportImport_\\d{8}_\\d{6}\\.csv")) return defect("file name - " + seen);
                    if (!lines[0].replace("\"", "").equals(CSV_HEADER)) return defect("columns differ from the import columns - " + seen);
                    if (lines.length - 1 != bills.size() || !missingBills.isEmpty()) return defect("bills missing " + missingBills + " - " + seen);
                    return passed(seen);
                });
    }

    private void gridAfterExport() {
        scenario("Grid after Export", "Payor " + PAYOR + "; Display; read the first row; Export to Excel; read it again",
                "Export leaves the grid unchanged (Self Pay, Self Balance, Receipt Amount, Amount to be settled still shown)",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> before = pe.firstRowOnScreen();
                    String keysBefore = pe.bills().get(0).get("keys");
                    pe.export();
                    Map<String, String> after = pe.firstRowOnScreen();
                    String keysAfter = pe.bills().get(0).get("keys");
                    List<String> blanked = new ArrayList<>();
                    for (Map.Entry<String, String> en : before.entrySet()) {
                        String a = after.getOrDefault(en.getKey(), "");
                        if (!en.getValue().isEmpty() && a.isEmpty()) blanked.add(en.getKey() + " '" + en.getValue() + "' -> ''");
                    }
                    String seen = "bill fields " + keysBefore + " -> " + keysAfter;
                    return blanked.isEmpty() ? passed("first row unchanged; " + seen) : defect("Export blanked the grid: " + blanked + "; " + seen);
                });
    }

    // ---- Import ---------------------------------------------------------------------------------------------------------------

    private void importWithoutFile() {
        scenario("Import without a file", "Payor " + PAYOR + "; Display; no file chosen; Import From Excel", "'Please select a file to import'",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    List<String> msg = pe.importFile(null, null);
                    return msg.toString().toLowerCase().contains("select a file") ? passed("messages " + msg) : defect("messages " + msg);
                });
    }

    private void importExportedFileUnchanged() {
        scenario("Import the exported file unchanged", "Payor " + PAYOR + "; Display; Export to Excel; import that file as it is",
                "Refused: 'No valid data found to import' naming the blank columns (Date, Bank Transaction No, Receipt Amount, Amount to be settled)",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Export e = pe.export();
                    if (!e.error.isEmpty()) return automation("export gave no file - " + e.error);
                    String[] d2 = displayed();
                    if (d2 != null) return d2;
                    List<String> msg = pe.importFile(e.fileName, e.text);
                    String m = msg.toString().toLowerCase();
                    boolean ok = m.contains("no valid data") && m.contains("date") && m.contains("bank transaction") && m.contains("amount to be settled");
                    return ok ? passed("messages " + msg) : defect("messages " + msg + "; grid " + pe.bills().size());
                });
    }

    private void importTextFile() {
        scenario("Import a .txt file", "Payor " + PAYOR + "; Display; choose notes.txt; Import From Excel", "'Please upload a valid Excel (.xlsx, .xls) or CSV file'",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    List<String> msg = pe.importFile("notes.txt", "Payment notes");
                    return msg.toString().toLowerCase().contains("valid excel") ? passed("messages " + msg) : defect("messages " + msg);
                });
    }

    private void importWrongPayor() {
        scenario("Import - wrong payor", "Payor " + PAYOR + "; Display; import a filled row whose Payor Name is " + OTHER_PAYOR,
                "Refused: 'Company name mismatch!'",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String r = row(b, "1.00", "A").replaceFirst(java.util.regex.Pattern.quote(PAYOR), OTHER_PAYOR);
                    return importCase(file(r), true, "mismatch", "a row for another payor");
                });
    }

    private void importWrongDateFormat() {
        scenario("Import - wrong date format", "Payor " + PAYOR + "; Display; import a filled row dated " + isoToday, "Refused: 'Date format must be DD/MM/YYYY'",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    return importCase(file(row(b, "1.00", "B").replace(today, isoToday)), true, "DD/MM/YYYY", "a " + isoToday + " date");
                });
    }

    private void importAmountAboveReceipt() {
        scenario("Import - amount above the receipt", "Payor " + PAYOR + "; Display; import Receipt Amount 0.50, Amount to be settled 1.00",
                "Refused: 'Bill Settled Amount cannot exceed Receipt Amount'",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "C", "0.50", b.get("invoice"), money(b.get("total")), money(b.get("balance")), "1.00", PAYMODE, "");
                    return importCase(file(r), true, "cannot exceed receipt", "an amount above the receipt");
                });
    }

    private void importAmountAboveBalance() {
        scenario("Import - amount above the bill balance", "Payor " + PAYOR + "; Display; import Amount to be settled = balance + 100 (receipt the same)",
                "Refused with a message about the bill balance",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String over = money(String.valueOf(amount(b.get("balance")) + 100));
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "D", over, b.get("invoice"), money(b.get("total")), money(b.get("balance")), over, PAYMODE, "");
                    String[] v = importCase(file(r), true, null, "an amount above the balance");
                    if ("PASS".equals(v[0]) && !v[1].toLowerCase().contains("balance"))
                        return defect("refused, but the message does not mention the balance (it talks about 'Payment No.' / 'Receipt Amount') - " + v[1]);
                    return v;
                });
    }

    private void importNegativeAmount() {
        scenario("Import - negative amount", "Payor " + PAYOR + "; Display; import Amount to be settled -1.00", "Refused",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "E", "1.00", b.get("invoice"), money(b.get("total")), money(b.get("balance")), "-1.00", PAYMODE, "");
                    return importCase(file(r), true, null, "a negative amount");
                });
    }

    private void importRaisedBalance() {
        scenario("Import - bill balance raised in the file", "Payor " + PAYOR + "; Display; import the first bill with 'Bill Balance Before Settlement' changed to 9999.00 and 5000.00 to settle (receipt 5000.00)",
                "Refused: the amount is checked against the bill's real balance, not the number in the file",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    if (amount(b.get("balance")) >= 5000) return blocked("bill " + b.get("invoice") + " balance is already RM " + b.get("balance"));
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "F", "5000.00", b.get("invoice"), money(b.get("total")), "9999.00", "5000.00", PAYMODE, "");
                    return importCase(file(r), true, null, "RM 5,000.00 against " + b.get("invoice") + " (real balance RM " + b.get("balance") + ")");
                });
    }

    private void importUnknownInvoice() {
        scenario("Import - unknown invoice", "Payor " + PAYOR + "; Display; import a filled row for invoice " + UNKNOWN_BILL, "Refused: the invoice is not one of the payor's bills",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "G", "1.00", UNKNOWN_BILL, "1.00", "1.00", "1.00", PAYMODE, "");
                    return importCase(file(r), true, null, "invoice " + UNKNOWN_BILL);
                });
    }

    private void importOtherPatientBill() {
        scenario("Import - bill not owed by this payor", "Payor " + PAYOR + "; Display; import a filled row for " + OTHER_BILL + " (a self-pay bill of another patient)",
                "Refused: the invoice is not one of the payor's bills",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    if (pe.bills().stream().anyMatch(b -> OTHER_BILL.equals(b.get("invoice")))) return blocked(OTHER_BILL + " is listed for " + PAYOR + " - pick another with -Dpei.otherBill");
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "H", "1.00", OTHER_BILL, "1.00", "1.00", "1.00", PAYMODE, "");
                    return importCase(file(r), true, null, "invoice " + OTHER_BILL);
                });
    }

    private void importSameInvoiceTwice() {
        scenario("Import - same invoice twice", "Payor " + PAYOR + "; Display; import two rows for the first bill, each settling its full balance (one bank transaction, receipt = 2 x balance)",
                "Refused: together the rows settle twice the bill balance",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String bal = money(b.get("balance")), twice = money(String.valueOf(amount(b.get("balance")) * 2));
                    String r = csvRow(PAYOR, today, "MBB" + stamp + "I", twice, b.get("invoice"), money(b.get("total")), bal, bal, PAYMODE, "");
                    return importCase(file(r, r), true, null, "2 x RM " + bal + " on " + b.get("invoice") + " (balance RM " + bal + ")");
                });
    }

    private void importFutureDate() {
        scenario("Import - future date", "Payor " + PAYOR + "; Display; import a filled row dated " + nextYear, "Refused: a payment cannot be dated in the future",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    return importCase(file(row(b, "1.00", "J").replace(today, nextYear)), true, null, "a payment dated " + nextYear);
                });
    }

    private void importValidRow() {
        scenario("Import - valid row", "Payor " + PAYOR + "; Display; import the first bill: Date today, Bank Transaction No MBB<stamp>K, Receipt 1.00, Amount to be settled 1.00",
                "'Successfully imported 1 records'; the grid shows that one bill with the imported values; Save enabled",
                () -> {
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    String[] v = importCase(file(row(b, "1.00", "K")), false, null, "a valid row");
                    if (!"PASS".equals(v[0])) return v;
                    List<Map<String, String>> rows = pe.bills();
                    Map<String, String> r = rows.isEmpty() ? null : rows.get(0);
                    boolean ok = rows.size() == 1 && r.get("invoice").equals(b.get("invoice")) && r.get("id").equals(b.get("id"))
                            && amount(r.get("settle")) == 1.0 && today.equals(r.get("date")) && pe.saveEnabled();
                    String seen = v[1] + "; row " + r;
                    return ok ? passed(seen) : defect("imported row differs from the file / bill " + b.get("invoice") + " (id " + b.get("id") + ") - " + seen);
                });
    }

    // ---- Save (writes) -----------------------------------------------------------------------------------------------------

    private void saveSettlement() {
        scenario("Save a settlement (RM 1.00)", "Payor " + PAYOR + "; Display; note the first bill's balance; import it with Receipt 1.00 / Amount to be settled 1.00; Save; Display again",
                "'Payment Export Import done successfully'; the form clears; the bill's balance is RM 1.00 lower",
                () -> {
                    if (!WRITE) return new String[]{"SKIPPED", "SKIPPED - run with -Dpei.write=off (no settlement saved)"};
                    String[] d = displayed();
                    if (d != null) return d;
                    Map<String, String> b = openBill();
                    if (b == null) return blocked("no bill with RM 1.00 balance");
                    double before = amount(b.get("balance"));
                    List<String> imp = pe.importFile("settle_" + stamp + ".csv", file(row(b, "1.00", "S")));
                    if (!imp.toString().toLowerCase().contains("successfully imported")) return defect("the valid row was not imported - " + imp);
                    com.kpj.pages.Billing_page.PaymentSettlement.PaymentExportImport.Outcome o = pe.save();
                    String log = b.get("invoice") + " balance RM " + money(b.get("balance")) + "; Save -> " + o;
                    if (!o.sent()) return defect("Save sent nothing - " + log);
                    if (o.status != 200 || !"1".equals(o.resultStatus())) return defect("Save failed - " + log);
                    savedSummary = "RM 1.00 on " + b.get("invoice") + " (bank transaction MBB" + stamp + "S)";
                    boolean msgOk = o.alerts.toString().toLowerCase().contains("done successfully");
                    boolean cleared = pe.bills().isEmpty();
                    String[] d2 = chosen(PAYOR);
                    if (d2 != null) return d2;
                    pe.display();
                    Map<String, String> again = null;
                    for (Map<String, String> x : pe.bills()) if (x.get("invoice").equals(b.get("invoice"))) again = x;
                    double after = again == null ? 0.0 : amount(again.get("balance"));
                    String seen = log + "; form cleared " + cleared + "; balance after RM " + (again == null ? "0.00 (bill no longer listed)" : money(again.get("balance")));
                    if (!msgOk) return defect("no success message - " + seen);
                    if (Math.abs((before - 1.0) - after) > 0.005) return defect("balance did not drop by RM 1.00 - " + seen);
                    return cleared ? passed(seen) : defect("form not cleared after Save - " + seen);
                });
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------------

    private static String cfgValue(String property, String env) {
        String v = System.getProperty(property);
        if (v == null || v.isBlank()) v = System.getenv(env);
        return v == null ? "" : v.trim();
    }

    private static double amount(String s) {
        if (s == null || s.trim().isEmpty()) return Double.NaN;
        try { return Double.parseDouble(s.replace(",", "").trim()); } catch (NumberFormatException e) { return Double.NaN; }
    }

    private static String money(String s) {
        double v = amount(s);
        return Double.isNaN(v) ? "" : String.format("%.2f", v);
    }
}
