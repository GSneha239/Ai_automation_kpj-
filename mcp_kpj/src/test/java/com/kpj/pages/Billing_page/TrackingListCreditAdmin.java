package com.kpj.pages.Billing_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Download;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Billing &gt; <b>Tracking List For Credit Admin</b> ({@code #/TrackinglistforCC}) - Page Object (recorded 2026-12-08, build v2026.12.07.637).
 *
 * <p>Two tabs share the From / To Date filter and the Search button ({@code fnFillBillDetails()}):</p>
 * <ul>
 *   <li><b>Tracking For Credit Admin</b>: the bills not yet followed up, each with a Select box ({@code billTForCC.IsSelected}) and a <b>Follow-up Assigned To</b> dropdown ({@code billTForCC.AssignToID}).
 *       <b>Save</b> ({@code fnIUDBill()}) answers "Tracking for Credit Admin saved successfully." and the bill then belongs to the other tab.</li>
 *   <li><b>Tracking List</b>: the followed-up bills (with an extra MRN filter {@code TrackingCC.MRNO}).</li>
 * </ul>
 * <p><b>Export to Excel</b> ({@code ShowExcelReport()}) says "Preparing Excel!" and downloads "Tracking for Credit Admin.xlsx": an address block, the title, the date range, a column header, one line per bill
 * and a print-date line. The file is read here with the JDK's own zip and XML classes (the project has no spreadsheet library).</p>
 */
public class TrackingListCreditAdmin extends BasePage {

    public TrackingListCreditAdmin(Page page) { super(page); }

    public String lastProblem = "", lastRoute = "", lastToast = "", lastAllToasts = "";
    public boolean toastOnScreen;
    public byte[] toastShot;

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const TICK=\"[ng-model='billTForCC.IsSelected']\";"
          + "const BILL=/^[A-Z]{2,4}[0-9]{6,}$/;"
          + "const table=()=>[...document.querySelectorAll('table')].filter(vis).find(t=>t.querySelector(TICK));"
          + "const rowsOf=()=>{ const t=table(); return t?[...t.querySelectorAll('tbody tr')].filter(r=>r.querySelector(TICK)):[]; };";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-tccold]') && !t.querySelector('[data-tccold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";

    // ---- navigation ------------------------------------------------------------------------------------------

    /** Menu button (when the side menu is closed) &gt; Billing &gt; Tracking List For Credit Admin - as recorded. */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        boolean toggled = false;
        // the side menu can start collapsed (build 2026.12.09): open it with the menu button first, as the recording did
        if (!onScreen() && Boolean.TRUE.equals(page.evaluate("() => /sidenav-collapsed|sidebar-collapse/.test(document.body.className)"))) {
            try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
            toggled = true;
            waitForAngular(1200);
        }
        for (int i = 0; i < 6 && !onScreen(); i++) {
            Object r = page.evaluate("() => {" + JS
                    + " const link=[...document.querySelectorAll('a[href]')].filter(vis).find(x=>/^#\\/trackinglistforcc$/i.test(x.getAttribute('href')||''));"
                    + " if(link){ link.click(); return 'link:'+link.getAttribute('href'); }"
                    + " const g=[...document.querySelectorAll('a')].filter(vis).find(x=>/^billing$/i.test(norm(x.textContent)));"
                    + " if(g){ g.click(); return 'group'; } return ''; }");
            String s = r == null ? "" : r.toString();
            if (s.startsWith("link:")) lastRoute = s.substring(5);
            else if (s.isEmpty() && !toggled) {
                try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
                toggled = true;
            }
            waitForAngular(2000);
        }
        try { page.waitForSelector("#FromDate", new Page.WaitForSelectorOptions().setTimeout(40000)); }
        catch (Exception e) { lastProblem = "the screen did not finish loading"; }
        waitForAngular(1500);
        return onScreen();
    }

    public boolean onScreen() { return page.url().toLowerCase().contains("trackinglistforcc"); }

    // ---- filters and search ----------------------------------------------------------------------------------

    /** From Date through its calendar, as recorded: open it, go back {@code monthsBack} months, click {@code day}. Returns what the box then shows. */
    public String pickFromDate(int monthsBack, int day) {
        try {
            page.locator("#FromDate").click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(600);
            for (int i = 0; i < monthsBack; i++) {
                page.locator("[ng-click='prevMonth()']:visible").first().click(new Locator.ClickOptions().setTimeout(5000));
                waitForAngular(150);
            }
            page.locator("[ng-click='setDatepickerDay(item)']:visible").getByText(String.valueOf(day), new Locator.GetByTextOptions().setExact(true)).first()
                    .click(new Locator.ClickOptions().setTimeout(5000));
            waitForAngular(700);
        } catch (Exception e) { lastProblem = "the From Date calendar could not be used: " + first(e); }
        return fromDate();
    }

    public String fromDate() { return dateValue("PatientData.FromDate"); }
    public String toDate() { return dateValue("PatientData.ToDate"); }

    private String dateValue(String model) {
        Object v = page.evaluate("(m) => { const e=document.querySelector(`[ng-model='${m}']`); return e?e.value:''; }", model);
        return v == null ? "" : v.toString();
    }

    /** Clicks Search and waits for the bills. Returns the number of bill rows on the "Tracking For Credit Admin" tab. */
    public int search() {
        try {
            page.locator("button[ng-click^='fnFillBillDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { lastProblem = "Search could not be clicked: " + first(e); return 0; }
        waitForAngular(2500);
        try { page.waitForFunction("() => document.querySelectorAll(\"[ng-model='billTForCC.IsSelected']\").length>0", null, new Page.WaitForFunctionOptions().setTimeout(20000)); }
        catch (Exception ignore) { }
        waitForAngular(2000);
        return billRows().size();
    }

    /** The bill rows on screen, each as {column header: cell text} (a dropdown cell gives its selected text). */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> billRows() {
        Object r = page.evaluate("() => {" + JS + " const t=table(); if(!t) return []; const h=[...t.querySelectorAll('thead th')].map(x=>norm(x.textContent));"
                + " return rowsOf().map(tr=>{ const o={}; h.forEach((n,i)=>{ const c=tr.children[i]; if(!c) return; const s=c.querySelector('select'); o[n]=s?norm((s.options[s.selectedIndex]||{}).textContent):norm(c.textContent); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(new LinkedHashMap<>((Map<String, String>) o));
        return out;
    }

    // ---- one bill ----------------------------------------------------------------------------------------------

    /** Marks the row of bill {@code billNo} with {@code data-tccrow} and returns a locator for it. */
    private Locator row(String billNo) {
        Object ok = page.evaluate("(b) => {" + JS + " document.querySelectorAll('tr[data-tccrow]').forEach(x=>x.removeAttribute('data-tccrow'));"
                + " const r=rowsOf().find(tr=>[...tr.children].some(c=>norm(c.textContent)===b)); if(!r) return false; r.setAttribute('data-tccrow','1'); r.scrollIntoView({block:'center', inline:'nearest'}); return true; }", billNo);
        if (!Boolean.TRUE.equals(ok)) lastProblem = "bill " + billNo + " is not in the list";
        return page.locator("tr[data-tccrow='1']");
    }

    public boolean tick(String billNo) {
        try {
            Locator box = row(billNo).locator("[ng-model='billTForCC.IsSelected']");
            if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(800);
            return row(billNo).locator("[ng-model='billTForCC.IsSelected']").isChecked();
        } catch (Exception e) { lastProblem = "the Select box could not be ticked: " + first(e); return false; }
    }

    /** Picks {@code staff} in the bill's Follow-up Assigned To dropdown (the first name offered when {@code staff} is not there). Returns what the dropdown then shows. */
    public String assign(String billNo, String staff) {
        try {
            Locator sel = row(billNo).locator("select[ng-model='billTForCC.AssignToID']").first();
            Object idx = sel.evaluate("(e, want) => { const o=[...e.options].map((x,i)=>({i,t:(x.textContent||'').replace(/\\s+/g,' ').trim(),v:x.value})); const hit=o.find(x=>x.t.toLowerCase()===want.toLowerCase()) || o.find(x=>x.v && !/^-+/.test(x.t)); return hit?hit.i:-1; }", staff);
            int i = idx instanceof Number ? ((Number) idx).intValue() : -1;
            if (i < 0) { lastProblem = "the dropdown offers nobody"; return ""; }
            sel.selectOption(new SelectOption().setIndex(i), new Locator.SelectOptionOptions().setTimeout(8000));
            waitForAngular(800);
            Object t = row(billNo).locator("select[ng-model='billTForCC.AssignToID']").first().evaluate("e => ((e.options[e.selectedIndex]||{}).textContent||'').replace(/\\s+/g,' ').trim()");
            return t == null ? "" : t.toString();
        } catch (Exception e) { lastProblem = "Follow-up Assigned To could not be selected: " + first(e); return ""; }
    }

    // ---- Save, Export and their messages ---------------------------------------------------------------------

    /** Starts collecting the messages that appear from now on. Messages already on screen are only marked (clearing them upsets the app's toast component). */
    private void watchMessages() {
        page.evaluate("() => { window.__tccToasts=[]; if(window.__tccObs) window.__tccObs.disconnect();"
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-tccold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-tccold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__tccToasts.includes(t)) window.__tccToasts.push(t); }); };"
                + " window.__tccObs=new MutationObserver(grab); window.__tccObs.observe(document.body,{childList:true,subtree:true}); }");
        toastShot = null;
        toastOnScreen = false;
        lastToast = "";
        lastAllToasts = "";
    }

    private static String clean(String toast) {
        return toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    private void readMessages() {
        Object all = page.evaluate("() => (window.__tccToasts||[]).join(' || ')");
        lastAllToasts = all == null ? "" : clean(all.toString());
        Object one = page.evaluate("() => { const a=window.__tccToasts||[]; return a.find(x=>/succe|saved|preparing/i.test(x)) || a[0] || ''; }");
        lastToast = one == null ? "" : clean(one.toString());
    }

    /** Clicks Save and returns the message the screen answers with; {@link #toastShot} is taken while it is on screen. */
    public String save() {
        watchMessages();
        try {
            page.locator("button[ng-click^='fnIUDBill']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) { lastProblem = "Save could not be clicked: " + first(e); return ""; }
        int hidden = 0;
        for (int i = 0; i < 150; i++) {
            if (Boolean.TRUE.equals(page.evaluate("() => (window.__tccToasts||[]).length > 0"))) {
                boolean painted = Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                if (painted || ++hidden > 40) {
                    try { toastShot = page.screenshot(); } catch (Exception ignore) { }
                    toastOnScreen = painted && Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                    break;
                }
            }
            page.waitForTimeout(100);
        }
        readMessages();
        waitForAngular(3000);   // let the list refresh after the save
        return lastToast;
    }

    /** What Export to Excel produced. */
    public static final class Export {
        public boolean downloaded;
        public String fileName = "", savedTo = "", message = "", problem = "";
        public long bytes;
    }

    /** Clicks Export to Excel and saves the download into {@code dir} as {@code <time>_<name>}. */
    public Export exportToExcel(Path dir, int waitMs) {
        Export x = new Export();
        watchMessages();
        try {
            Locator button = page.locator("button[ng-click^='ShowExcelReport']:visible").first();
            button.scrollIntoViewIfNeeded();
            Download d = page.waitForDownload(new Page.WaitForDownloadOptions().setTimeout(waitMs), () -> button.click(new Locator.ClickOptions().setTimeout(8000)));
            try { toastShot = page.screenshot(); } catch (Exception ignore) { }
            x.downloaded = true;
            x.fileName = d.suggestedFilename() == null ? "" : d.suggestedFilename();
            Files.createDirectories(dir);
            Path target = dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")) + "_" + (x.fileName.isEmpty() ? "export.xlsx" : x.fileName).replaceAll("[^A-Za-z0-9._-]", "_"));
            d.saveAs(target);
            x.problem = d.failure() == null ? "" : d.failure();
            x.savedTo = target.toAbsolutePath().toString();
            x.bytes = Files.size(target);
        } catch (Exception e) { x.problem = "no file was downloaded: " + first(e); }
        readMessages();
        x.message = lastAllToasts;
        return x;
    }

    // ---- the Excel file --------------------------------------------------------------------------------------------

    /** The first worksheet as rows of cell texts (blank rows left out). Throws when the file is not a readable .xlsx. */
    public static List<List<String>> readXlsx(Path file) throws Exception {
        byte[] shared = null, sheet = null;
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(file))) {
            for (ZipEntry e = zip.getNextEntry(); e != null; e = zip.getNextEntry()) {
                if (e.getName().equals("xl/sharedStrings.xml")) shared = zip.readAllBytes();
                else if (e.getName().equals("xl/worksheets/sheet1.xml")) sheet = zip.readAllBytes();
            }
        }
        if (sheet == null) throw new IllegalStateException("not an Excel workbook: it has no first worksheet");
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
        List<String> strings = new ArrayList<>();
        if (shared != null) {
            NodeList items = f.newDocumentBuilder().parse(new ByteArrayInputStream(shared)).getElementsByTagNameNS("*", "si");
            for (int i = 0; i < items.getLength(); i++) strings.add(textOf((Element) items.item(i)));
        }
        List<List<String>> rows = new ArrayList<>();
        NodeList rowNodes = f.newDocumentBuilder().parse(new ByteArrayInputStream(sheet)).getElementsByTagNameNS("*", "row");
        for (int i = 0; i < rowNodes.getLength(); i++) {
            List<String> row = new ArrayList<>();
            NodeList cells = ((Element) rowNodes.item(i)).getElementsByTagNameNS("*", "c");
            for (int k = 0; k < cells.getLength(); k++) {
                Element c = (Element) cells.item(k);
                int column = columnOf(c.getAttribute("r"), row.size());
                while (row.size() < column) row.add("");
                String type = c.getAttribute("t");
                NodeList v = c.getElementsByTagNameNS("*", "v");
                String value = "inlineStr".equals(type) ? textOf(c) : v.getLength() == 0 ? "" : v.item(0).getTextContent();
                if ("s".equals(type) && !value.isEmpty()) value = strings.get(Integer.parseInt(value.trim()));
                row.add(value.trim());
            }
            if (row.stream().anyMatch(s -> !s.isEmpty())) rows.add(row);
        }
        return rows;
    }

    private static String textOf(Element e) {
        StringBuilder b = new StringBuilder();
        NodeList t = e.getElementsByTagNameNS("*", "t");
        for (int i = 0; i < t.getLength(); i++) {
            Node n = t.item(i);
            b.append(n.getTextContent());
        }
        return b.toString();
    }

    private static int columnOf(String ref, int fallback) {
        int c = 0, i = 0;
        while (i < ref.length() && Character.isLetter(ref.charAt(i))) c = c * 26 + (Character.toUpperCase(ref.charAt(i++)) - 'A' + 1);
        return c == 0 ? fallback : c - 1;
    }

    /** The evidence picture of the workbook (it has no screen of its own): its rows shown as a table in a temporary tab. {@code headerRow} is highlighted. */
    public byte[] excelPicture(List<List<String>> rows, int headerRow, String title, Path pngFile) {
        StringBuilder h = new StringBuilder("<!doctype html><meta charset='utf-8'><style>body{font-family:'Segoe UI',Arial;margin:16px}table{border-collapse:collapse;font-size:12px}"
                + "td{border:1px solid #c9ced6;padding:3px 8px;white-space:nowrap}tr.head td{background:#8f7564;color:#fff;font-weight:600}</style><h3>" + html(title) + "</h3><table>");
        int columns = 1;
        for (List<String> r : rows) columns = Math.max(columns, r.size());
        for (int i = 0; i < rows.size(); i++) {
            List<String> r = rows.get(i);
            h.append(i == headerRow ? "<tr class='head'>" : "<tr>");
            if (i < headerRow) h.append("<td colspan='").append(columns).append("'>").append(html(String.join("  ", r).trim())).append("</td>");
            else for (int c = 0; c < columns; c++) h.append("<td>").append(html(c < r.size() ? r.get(c) : "")).append("</td>");
            h.append("</tr>");
        }
        h.append("</table>");
        Page viewer = null;
        try {
            viewer = page.context().newPage();
            viewer.setContent(h.toString());
            viewer.waitForTimeout(300);
            byte[] png = viewer.screenshot(new Page.ScreenshotOptions().setFullPage(true).setTimeout(30000));
            if (pngFile != null) Files.write(pngFile, png);
            return png;
        } catch (Exception e) {
            lastProblem = "no picture of the workbook: " + first(e);
            return null;
        } finally {
            if (viewer != null) { try { viewer.close(); } catch (Exception ignore) { } }
            try { page.bringToFront(); } catch (Exception ignore) { }
        }
    }

    private static String html(String s) { return String.valueOf(s).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;"); }

    // ---- the "Tracking List" tab ---------------------------------------------------------------------------------

    /** Opens the "Tracking List" tab, searches (by {@code mrn} when the bill is not in the first result) and returns who the bill is assigned to; "" when the bill is not found. */
    public String trackedAssignee(String billNo, String mrn) {
        try {
            page.evaluate("() => {" + JS + " const t=[...document.querySelectorAll('.nav-tabs a, ul.nav a')].filter(vis).find(x=>norm(x.textContent)==='Tracking List'); if(t) t.click(); }");
            waitForAngular(2500);
            page.locator("button[ng-click^='fnFillBillDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(5000);
            String found = assigneeOf(billNo);
            if (found.isEmpty() && !mrn.isEmpty()) {
                page.locator("[ng-model='TrackingCC.MRNO']:visible").first().fill(mrn);
                page.locator("button[ng-click^='fnFillBillDetails']:visible").first().click(new Locator.ClickOptions().setTimeout(6000));
                waitForAngular(5000);
                found = assigneeOf(billNo);
            }
            return found;
        } catch (Exception e) { lastProblem = "the Tracking List tab could not be read: " + first(e); return ""; }
    }

    private String assigneeOf(String billNo) {
        Object t = page.evaluate("(b) => {" + JS
                + " const r=[...document.querySelectorAll('table tbody tr')].filter(vis).find(tr=>[...tr.children].some(c=>norm(c.textContent)===b)); if(!r) return '';"
                + " r.scrollIntoView({block:'center', inline:'nearest'}); const s=r.querySelector('select'); if(s){ s.scrollIntoView({block:'center', inline:'center'}); return norm((s.options[s.selectedIndex]||{}).textContent); } return norm(r.textContent); }", billNo);
        return t == null ? "" : t.toString();
    }

    private static String first(Exception e) { return String.valueOf(e.getMessage()).split("\n")[0]; }
}
