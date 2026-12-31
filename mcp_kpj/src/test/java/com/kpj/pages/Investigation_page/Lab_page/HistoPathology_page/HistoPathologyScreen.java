package com.kpj.pages.Investigation_page.Lab_page.HistoPathology_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Investigation &gt; Lab &gt; Histo Pathology &gt; <b>Specimen Collection</b> ({@code #/SpecimenCollection}), <b>Grossing</b> ({@code #/Grossing}),
 * <b>Sliding</b> ({@code #/Slideing}), <b>Issue Block And Slide</b> ({@code #/IssueBlockOnSlid}) and <b>Histo Report Delivery</b> ({@code #/HistoReportDelivery}).
 *
 * <p>The screens are built the same way: a filter (date range with times, Patient Type, Search), the <b>List of Orders</b> and the <b>Test Details</b>.
 * Clicking an order fills Test Details with that order's tests only; the test itself is then selected with the tick in its Select column. The action
 * button opens a small dialog that has to be filled before anything is saved:</p>
 * <ul>
 *   <li><b>Specimen</b>: No of Container (required), Sample Suitability, Remark, OK. One Histo No is created per container.</li>
 *   <li><b>Gross</b>: No of Cassette/Block (required), Make (creates one row per block), Block Comment, Note, OK. A Histo No can be grossed only once:
 *       it turns green in the list, and for it Make and OK are switched off.</li>
 *   <li><b>Slide</b>: Select Block, No of Slides, Make (creates one row per slide), Slide Comment, OK. The slides already saved for the specimen are
 *       listed in the lower table of the same dialog. Only grossed specimens are listed on this screen.</li>
 *   <li><b>Transfer</b> (Issue Block And Slide; no time boxes in its filter): tick the blocks under Gross and the slides under Slide, Issue BY, OK. A specimen
 *       can be issued only once: OK is then switched off. The slides are read only the first time the window is opened, so for another specimen the
 *       screen has to be opened again (application fault, seen 29/12/2026).</li>
 *   <li><b>Delivered</b> (Histo Report Delivery; its filter also needs a Sub Group, and List of Orders has to be opened first): Delivered By, which is the
 *       signed-in user and cannot be changed, then Save.</li>
 * </ul>
 */
public class HistoPathologyScreen extends BasePage {

    public static final String SPECIMEN_COLLECTION = "Specimen Collection", GROSSING = "Grossing", SLIDING = "Sliding", ISSUE = "Issue Block And Slide",
            REPORT_DELIVERY = "Histo Report Delivery";

    private static final String TESTS = "#grid2";
    /** The list of orders: #grid1 on Issue Block And Slide and Histo Report Delivery, #tokengenerationgrid on the other screens. */
    private final String ordersGrid;
    /** What the filter's fields are called: ReportDelivery on Histo Report Delivery, SampleCollection on the other screens. */
    private final String filter;
    private static final String JS = "const norm=s=>(s||'').replace(/\\s+/g,' ').trim(); const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
            + " const ents=id=>{ const r=document.querySelector(id+' .ui-grid-row'); return r? angular.element(r).scope().grid.rows.filter(x=>x.visible!==false).map(x=>x.entity) : []; };";

    private final String screen, route;
    /** Why the last action did not work, "" when it did. */
    public String problem = "";

    public HistoPathologyScreen(Page page, String screen) {
        super(page);
        this.screen = screen;
        this.route = GROSSING.equals(screen) ? "#/Grossing" : SLIDING.equals(screen) ? "#/Slideing" : ISSUE.equals(screen) ? "#/IssueBlockOnSlid"
                : REPORT_DELIVERY.equals(screen) ? "#/HistoReportDelivery" : "#/SpecimenCollection";
        this.ordersGrid = ISSUE.equals(screen) || REPORT_DELIVERY.equals(screen) ? "#grid1" : "#tokengenerationgrid";
        this.filter = REPORT_DELIVERY.equals(screen) ? "ReportDelivery" : "SampleCollection";
    }

    /** One test of the Test Details list. */
    public static class TestRow {
        public String orderNo = "", histoNo = "", test = "", mrn = "", patient = "";
        /** Already grossed (shown in green). */
        public boolean grossed;
        @Override public String toString() { return (histoNo.isEmpty() ? "" : "Histo No " + histoNo + ", ") + test + ", " + patient + " (" + mrn + ")"; }
    }

    // ---- navigation ------------------------------------------------------------------------------------------------

    /** Opens the screen through the menu: Investigation, Lab, Histo Pathology, then the screen's own entry. */
    public boolean open() {
        for (int attempt = 0; attempt < 2; attempt++) {
            expandMenuEntry(null, "^Investigation$");
            expandMenuEntry("^Investigation$", "^Lab$");
            expandMenuEntry("^Investigation$", "^Histo Pathology$");
            Locator link = page.locator("a[href='" + route + "']:visible").first();
            try { link.click(new Locator.ClickOptions().setTimeout(8000)); }
            catch (Exception e) { problem = "the menu entry " + screen + " was not shown"; continue; }
            try {
                page.waitForFunction("([r, f]) => location.hash.toLowerCase()===r.toLowerCase() && !!document.querySelector(\"input[ng-model='\"+f+\".FromDate']\") && !!document.querySelector('#grid2')",
                        Arrays.asList(route, filter), new Page.WaitForFunctionOptions().setTimeout(20000));
                waitForAngular(2000);
                problem = "";
                return true;
            } catch (Exception e) { problem = "the screen did not open"; }
        }
        return false;
    }

    // ---- filter ----------------------------------------------------------------------------------------------------

    /** Enters the date range and times. Returns what the boxes then show, "from - to". */
    public String enterRange(String from, String fromTime, String to, String toTime) {
        Object on = page.evaluate("(f) => { const e=document.querySelector(\"input[ng-model='\"+f+\".IsDateRange']\"); if(e && !e.checked) e.click(); return !e || e.checked; }", filter);
        if (!Boolean.TRUE.equals(on)) problem = "Date Range could not be switched on";
        waitForAngular(300);
        setBox(filter + ".ToDate", 0, to);         // To first: a From Date after the To Date is refused
        setBox(filter + ".FromDate", 0, from);
        setBox("inputTime", 0, fromTime);
        setBox("inputTime", 1, toTime);
        waitForAngular(500);
        page.evaluate("() => document.body.click()");
        return box(filter + ".FromDate", 0) + " " + box("inputTime", 0) + " - " + box(filter + ".ToDate", 0) + " " + box("inputTime", 1);
    }

    private void setBox(String model, int index, String value) {
        page.evaluate("([m, i, v]) => {" + JS + " const e=[...document.querySelectorAll('input')].filter(x=>x.getAttribute('ng-model')===m && vis(x))[i]; if(!e) return;"
                + " e.focus(); e.value=v; ['input','change'].forEach(n=>e.dispatchEvent(new Event(n,{bubbles:true}))); e.blur(); }", Arrays.asList(model, index, value));
        waitForAngular(250);
    }

    private String box(String model, int index) {
        return String.valueOf(page.evaluate("([m, i]) => {" + JS + " const e=[...document.querySelectorAll('input')].filter(x=>x.getAttribute('ng-model')===m && vis(x))[i]; return e? e.value : ''; }",
                Arrays.asList(model, index)));
    }

    /** The filter of Issue Block And Slide, which has dates only. Returns what the boxes then show, "from - to". */
    public String enterDates(String from, String to) {
        setBox("SampleCollection.ToDate", 0, to);
        setBox("SampleCollection.FromDate", 0, from);
        waitForAngular(400);
        page.evaluate("() => document.body.click()");
        return box("SampleCollection.FromDate", 0) + " - " + box("SampleCollection.ToDate", 0);
    }

    /** Selects Patient Type (OPD / IPD / All). */
    public boolean choosePatientType(String text) { return radio(filter + ".OPDIPD", text); }

    /** Specimen Collection only: Non Collected / Collected / All. */
    public boolean chooseStatus(String text) { return radio("SampleCollection.SampleCollected", text); }

    private boolean radio(String model, String text) {
        Object r = page.evaluate("([m, t]) => {" + JS + " const e=[...document.querySelectorAll('input[type=radio]')].filter(vis).find(x=>x.getAttribute('ng-model')===m"
                + "   && norm(x.nextSibling? x.nextSibling.textContent : '')===t); if(!e) return false; e.click(); return e.checked; }", Arrays.asList(model, text));
        waitForAngular(500);
        return Boolean.TRUE.equals(r);
    }

    /** Clicks Search and returns the orders listed, "date, order no, patient (MRN)". */
    public List<String> search() {
        watchToasts();
        try { page.locator("button[ng-click^='GetOrderTestDetails']:visible, button[ng-click^='fnSearchorderbooking']:visible, button[ng-click^='fnGetAllReportDelivery']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { problem = "Search could not be clicked"; return new ArrayList<>(); }
        waitForAngular(2500);
        for (int i = 0; i < 20 && orders().isEmpty() && shownToasts().isEmpty(); i++) waitForAngular(500);
        waitForAngular(700);
        return orders();
    }

    // ---- the two lists ---------------------------------------------------------------------------------------------

    public List<String> orders() {
        List<String> out = new ArrayList<>();
        Object r = page.evaluate("(g) => {" + JS + " return ents(g).map(x=>[x.date, x.orderno, norm(x.patientName)+' ('+(x.mrno||'')+')'].join(', ')); }", ordersGrid);
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Order number of an entry of {@link #orders()}. */
    public static String orderNo(String order) { String[] p = order.split(", "); return p.length > 1 ? p[1] : ""; }

    public List<TestRow> tests() {
        List<TestRow> out = new ArrayList<>();
        Object r = page.evaluate("(g) => {" + JS + " return ents(g).map(x=>[x.orderno, x.sampleno, norm(x.testname), x.mrno, norm(x.patientName), x.grossingidforcolor? '1' : '0'].map(v=>v==null? '' : String(v))); }", TESTS);
        if (r instanceof List) for (Object o : (List<?>) r) {
            List<?> c = (List<?>) o;
            TestRow t = new TestRow();
            t.orderNo = str(c, 0); t.histoNo = str(c, 1); t.test = str(c, 2); t.mrn = str(c, 3); t.patient = str(c, 4); t.grossed = "1".equals(str(c, 5));
            out.add(t);
        }
        return out;
    }

    private static String str(List<?> c, int i) { return i < c.size() && c.get(i) != null ? String.valueOf(c.get(i)) : ""; }

    /** Clicks the order in List of Orders and waits until Test Details holds that order's tests only. */
    public List<TestRow> selectOrder(String orderNo) {
        Locator row = page.locator(ordersGrid + " .ui-grid-render-container-body .ui-grid-row").filter(new Locator.FilterOptions().setHasText(orderNo)).first();
        try { row.locator(".ui-grid-cell").nth(1).click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { problem = "order " + orderNo + " could not be selected"; return new ArrayList<>(); }
        for (int i = 0; i < 24; i++) {
            waitForAngular(500);
            List<TestRow> t = tests();
            if (i > 1 && !t.isEmpty() && t.stream().allMatch(x -> orderNo.equals(x.orderNo))) return t;
        }
        problem = "the tests of order " + orderNo + " were not shown in Test Details";
        return new ArrayList<>();
    }

    /** Selects one test with the tick of its Select column; any other selected test is cleared. {@code index} counts the rows of {@link #tests()}. */
    public boolean selectTest(int index) {
        Object before = selectedTests();
        for (int pass = 0; pass < 3; pass++) {
            List<Integer> sel = selectedTests();
            if (sel.size() == 1 && sel.get(0) == index) return true;
            int click = index;
            for (int s : sel) if (s != index) click = s;       // clear another selected row first
            Locator tick = page.locator(TESTS + " .ui-grid-selection-row-header-buttons:visible");
            int extra = tick.count() - tests().size();           // the header's own "select all" tick comes first
            try { tick.nth(Math.max(0, extra) + click).click(new Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { problem = "the test could not be selected"; return false; }
            waitForAngular(900);
        }
        List<Integer> sel = selectedTests();
        boolean ok = sel.size() == 1 && sel.get(0) == index;
        if (!ok) problem = "the test could not be selected (selected rows before " + before + ", now " + sel + ")";
        return ok;
    }

    private List<Integer> selectedTests() {
        List<Integer> out = new ArrayList<>();
        Object r = page.evaluate("(g) => { const r=document.querySelector(g+' .ui-grid-row'); if(!r) return []; const o=[]; angular.element(r).scope().grid.rows.filter(x=>x.visible!==false).forEach((x,i)=>{ if(x.isSelected) o.push(i); }); return o; }", TESTS);
        if (r instanceof List) for (Object o : (List<?>) r) out.add(((Number) o).intValue());
        return out;
    }

    // ---- QR code ---------------------------------------------------------------------------------------------------

    /** Clicks QR Code; returns the patient details printed beside the code, "" when no code picture was shown. */
    public String showQrCode() {
        watchToasts();
        Locator b = page.locator("button[ng-click^='CreateQR']:visible").first();
        try {
            if (b.isDisabled()) { problem = "the QR Code button is switched off"; return ""; }
            b.click(new Locator.ClickOptions().setTimeout(6000));
            page.waitForFunction("() => { const m=document.getElementById('ShowQR1'); const i=m && [...m.querySelectorAll('img')].find(x=>x.offsetWidth>50 && x.complete && x.naturalWidth>50); return !!i; }",
                    null, new Page.WaitForFunctionOptions().setTimeout(20000));
        } catch (Exception e) { problem = "no QR code was shown" + (shownToasts().isEmpty() ? "" : "; message " + shownToasts()); return ""; }
        waitForAngular(700);
        return String.valueOf(page.evaluate("() => (document.getElementById('ShowQR1').innerText||'').replace(/\\s+/g,' ').replace(/^×?\\s*QR Show\\s*/,'').replace(/\\s*Print\\s+Close\\s*$/,'').trim()"));
    }

    public boolean closeQrCode() {
        try {
            page.locator("#ShowQR1 button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Close\\s*$"))).first().click(new Locator.ClickOptions().setTimeout(6000));
            return hidden("#ShowQR1");
        } catch (Exception e) { problem = "the QR code window could not be closed"; return false; }
    }

    // ---- Specimen dialog -------------------------------------------------------------------------------------------

    public boolean openSpecimenDialog() { return openDialog("#specimanCollectionModal"); }

    /** Fills No of Container, Sample Suitability and Remark. Returns the suitability selected, "" when the dialog could not be filled. */
    public String fillSpecimen(int containers, String suitability, String remark) {
        String d = "#specimanCollectionModal ";
        try {
            page.locator(d + "input[ng-model='SpecimenCollection.noofspecimen']").fill(String.valueOf(containers));
            Object picked = page.evaluate("(want) => {" + JS + " const s=document.querySelector(\"#specimanCollectionModal select[ng-model='SpecimenCollection.samplesuitabilityid']\"); if(!s) return '';"
                    + " const os=[...s.options].filter(o=>o.value && !/^-*\\s*select/i.test(norm(o.text))); const o=os.find(x=>norm(x.text)===want) || os.find(x=>/^suitable/i.test(norm(x.text))) || os[0]; if(!o) return '';"
                    + " s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); return norm(o.text); }", suitability);
            page.locator(d + "textarea[ng-model='SpecimenCollection.samplesutabilityremark']").fill(remark);
            waitForAngular(500);
            return String.valueOf(picked);
        } catch (Exception e) { problem = "the Specimen Collection window could not be filled"; return ""; }
    }

    // ---- Gross dialog ----------------------------------------------------------------------------------------------

    public boolean openGrossDialog() { return openDialog("#GrossModal"); }

    /** Enters the number of blocks, clicks Make, and fills every Block Comment and the Note. Returns the Block Ids made. */
    public List<String> fillGross(int blocks, String comment, String note) {
        List<String> ids = new ArrayList<>();
        try {
            page.locator("#GrossModal input[ng-model='SpecimenCollection.blockno']").fill(String.valueOf(blocks));
            Locator make = page.locator("#GrossModal button[ng-click^='makeGross']");
            if (make.isDisabled()) { problem = "Make is switched off: this Histo No is already grossed"; return ids; }
            make.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(1200);
            Locator boxes = page.locator("#GrossModal input[ng-model='Gross.blockcomment']");
            for (int i = 0; i < boxes.count(); i++) boxes.nth(i).fill(comment + " " + (i + 1));
            page.locator("#GrossModal textarea[ng-model='SpecimenCollection.grossnote']").fill(note);
            waitForAngular(400);
        } catch (Exception e) { problem = "the Gross window could not be filled"; return ids; }
        ids = blockIds();
        if (ids.size() != blocks) problem = "Make created " + ids.size() + " block(s) instead of " + blocks;
        return ids;
    }

    /** The Block Ids shown in the Gross window. */
    public List<String> blockIds() {
        List<String> out = new ArrayList<>();
        Object r = page.evaluate("() => [...document.querySelectorAll('#GrossModal tr[ng-repeat]')].map(t=>(t.cells[0].innerText||'').trim()).filter(t=>t)");
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    public boolean closeGrossDialog() {
        try { page.locator("#GrossModal button[ng-click^='cancelGross']").click(new Locator.ClickOptions().setTimeout(6000)); return hidden("#GrossModal"); }
        catch (Exception e) { return false; }
    }

    // ---- Slide dialog ----------------------------------------------------------------------------------------------

    public boolean openSlideDialog() {
        if (!openDialog("#SlideModal")) return false;
        for (int i = 0; i < 16 && slideBlocks().isEmpty(); i++) waitForAngular(500);
        waitForAngular(700);
        return true;
    }

    /** The blocks offered in Select Block. */
    public List<String> slideBlocks() {
        return texts("() => { const s=document.querySelector(\"#SlideModal select[ng-model='Slideing.block']\"); return s? [...s.options].map(o=>o.text.trim()).filter(t=>t && !/^select$/i.test(t)) : []; }");
    }

    /** The slides already saved for the selected specimen (lower table), "slide id, comment". */
    public List<String> savedSlides() {
        return texts("() => [...document.querySelectorAll(\"#SlideModal tr[ng-repeat*='GrossSlideList']\")].map(t=>[...t.cells].slice(0,2).map(c=>c.innerText.trim()).join(', '))");
    }

    /** The slides made and not saved yet (upper table), by Slide ID. */
    public List<String> newSlides() {
        return texts("() => [...document.querySelectorAll(\"#SlideModal tr[ng-repeat*='in slideList']\")].map(t=>t.cells[0].innerText.trim())");
    }

    private List<String> texts(String js) {
        List<String> out = new ArrayList<>();
        Object r = page.evaluate(js);
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Selects the block; returns what Select Block then shows. */
    public String chooseSlideBlock(String block) {
        page.evaluate("(b) => { const s=document.querySelector(\"#SlideModal select[ng-model='Slideing.block']\"); const o=s && [...s.options].find(x=>x.text.trim()===b); if(!o) return;"
                + " s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); }", block);
        waitForAngular(1200);
        return String.valueOf(page.evaluate("() => { const c=document.querySelector('#SlideModal #s2id_block .select2-chosen'); return c? c.textContent.trim() : ''; }"));
    }

    /** Enters No of Slides, clicks Make and fills every Slide Comment. Returns the Slide IDs made. */
    public List<String> makeSlides(int slides, String comment) {
        try {
            page.locator("#SlideModal input[ng-model='Slideing.noofslides']").fill(String.valueOf(slides));
            Locator make = page.locator("#SlideModal button[ng-click^='makeslide']");
            if (make.isDisabled()) { problem = "Make is switched off"; return new ArrayList<>(); }
            make.click(new Locator.ClickOptions().setTimeout(6000));
            waitForAngular(1200);
            Locator boxes = page.locator("#SlideModal [ng-model='slide.slidecomment']");
            for (int i = 0; i < boxes.count(); i++) boxes.nth(i).fill(comment + " " + (i + 1));
            waitForAngular(400);
        } catch (Exception e) { problem = "the slides could not be made"; return new ArrayList<>(); }
        List<String> made = newSlides();
        if (made.size() != slides) problem = "Make created " + made.size() + " slide(s) instead of " + slides;
        return made;
    }

    public boolean closeSlideDialog() {
        try {
            page.locator("#SlideModal button[ng-click^='cancelSliding']").click(new Locator.ClickOptions().setTimeout(6000));
            boolean closed = hidden("#SlideModal");
            waitForAngular(1500);                             // the lists are read again after Close
            return closed;
        } catch (Exception e) { return false; }
    }

    // ---- Transfer dialog (Issue Block And Slide) -------------------------------------------------------------------

    private static final String TRANSFER = "#SampleCollectionModal", GROSS_ROW = TRANSFER + " tr:has(input[ng-model='Gross.isselected'])", SLIDE_ROW = TRANSFER + " tr:has(input[ng-model='slide.isselected'])";

    public boolean openTransferDialog() {
        if (!openDialog(TRANSFER)) return false;
        for (int i = 0; i < 12 && (transferRows(true).isEmpty() || transferRows(false).isEmpty()); i++) waitForAngular(500);
        waitForAngular(700);
        return true;
    }

    /** The rows under Gross ({@code gross}) or Slide: {id, "1" when ticked}. */
    public List<String[]> transferRows(boolean gross) {
        List<String[]> out = new ArrayList<>();
        Locator rows = page.locator(gross ? GROSS_ROW : SLIDE_ROW);
        for (int i = 0; i < rows.count(); i++)
            out.add(new String[]{rows.nth(i).locator("td").nth(gross ? 1 : 2).innerText().trim(), rows.nth(i).locator("input[type='checkbox']").first().isChecked() ? "1" : "0"});
        return out;
    }

    /** True while the specimen can still be issued. */
    public boolean canIssue() { return page.locator(TRANSFER + " button[ng-click^='IUDEssueAndBlock']").isEnabled(); }

    /** Ticks a row under Gross or Slide. */
    public boolean tickTransferRow(boolean gross, int index) {
        Locator box = page.locator(gross ? GROSS_ROW : SLIDE_ROW).nth(index).locator("input[type='checkbox']").first();
        try { if (!box.isChecked()) box.click(new Locator.ClickOptions().setTimeout(6000)); waitForAngular(300); return box.isChecked(); }
        catch (Exception e) { problem = "the row could not be selected"; return false; }
    }

    /** Selects the first person in Issue BY; returns the name, "" when nobody is offered. */
    public String chooseIssueBy() {
        Object r = page.evaluate("() => { const s=document.querySelector(\"#SampleCollectionModal select[ng-model='SampleCollection.samplecollectedbyid']\"); const o=s && [...s.options].find(x=>x.value && !/^select$/i.test(x.text.trim()));"
                + " if(!o) return ''; s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); return s.options[s.selectedIndex].text.trim(); }");
        waitForAngular(500);
        return r == null ? "" : r.toString();
    }

    public boolean closeTransferDialog() {
        try {
            page.locator(TRANSFER + " button:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*Close\\s*$"))).first().click(new Locator.ClickOptions().setTimeout(6000));
            return hidden(TRANSFER);
        } catch (Exception e) { return false; }
    }

    // ---- Histo Report Delivery -------------------------------------------------------------------------------------

    private static final String DELIVERED = "#CashModal";

    /** Delivered / Not Delivered of the filter. */
    public boolean chooseDelivered(boolean delivered) { return radio("ReportDelivery.ReportUploaded", delivered ? "Delivered" : "Not Delivered"); }

    /** Selects the Sub Group (required for the search). Returns what the box then shows, "" when it is not offered. */
    public String chooseSubGroup(String name) {
        Object r = page.evaluate("(n) => { const s=document.querySelector('#subgroupid'); const o=s && [...s.options].find(x=>x.text.trim()===n); if(!o) return '';"
                + " s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); return s.options[s.selectedIndex].text.trim(); }", name);
        waitForAngular(500);
        return r == null ? "" : r.toString();
    }

    /** Opens the List of Orders panel, which is closed at first. The Search fills the list only while the panel is open. */
    public boolean openOrdersPanel() {
        try {
            if (!page.locator("#grid1").isVisible()) page.locator("#lstOrder").click(new Locator.ClickOptions().setTimeout(6000));
            page.waitForFunction("() => { const g=document.querySelector('#grid1'); return !!g && g.offsetHeight>50; }", null, new Page.WaitForFunctionOptions().setTimeout(8000));
            waitForAngular(1500);
            return true;
        } catch (Exception e) { problem = "the List of Orders could not be opened"; return false; }
    }

    /** Clicks Delivered and waits for its window. */
    public boolean openDeliveredDialog() {
        watchToasts();
        try {
            page.locator("button[ng-click^='opendeliveredpopup']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
            page.waitForFunction("(s) => { const m=document.querySelector(s); return !!m && m.offsetHeight>0; }", DELIVERED, new Page.WaitForFunctionOptions().setTimeout(10000));
            waitForAngular(1000);
            return true;
        } catch (Exception e) { problem = "the window did not open" + (shownToasts().isEmpty() ? "" : "; message " + shownToasts()); return false; }
    }

    /** Fills Delivered By. The application enters the signed-in user and locks the box; a person is selected only when the box is empty and can be used. Returns the name shown. */
    public String fillDeliveredBy() {
        Object r = page.evaluate("() => { const s=document.querySelector('#CashModal #deliveredby'); if(!s) return ''; const blank=o=>!o||!o.value||/^select$/i.test(o.text.trim());"
                + " if(blank(s.options[s.selectedIndex]) && !s.disabled){ const o=[...s.options].find(x=>!blank(x)); if(o){ s.value=o.value; s.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(s).trigger('change'); } }"
                + " const o=s.options[s.selectedIndex]; return blank(o)? '' : o.text.trim(); }");
        waitForAngular(400);
        return r == null ? "" : r.toString();
    }

    public boolean closeDeliveredDialog() {
        try { page.locator(DELIVERED + " button[ng-click^='resetForm']").click(new Locator.ClickOptions().setTimeout(6000)); return hidden(DELIVERED); }
        catch (Exception e) { return false; }
    }

    /** True once the application tried to e-mail the patient after the delivery (see {@link #blockPatientEmail}). */
    public boolean emailBlocked;

    /** After a delivery the application may e-mail the report to the patient; a test must not do that, so this one request is answered here and never leaves the browser. */
    public void blockPatientEmail() {
        page.route(Pattern.compile("SendSMsandEmail", Pattern.CASE_INSENSITIVE), r -> {
            emailBlocked = true;
            r.fulfill(new com.microsoft.playwright.Route.FulfillOptions().setStatus(200).setContentType("application/json").setBody("[]"));
        });
    }

    // ---- dialogs and saving ----------------------------------------------------------------------------------------

    private boolean openDialog(String id) {
        watchToasts();
        try {
            page.locator("button[ng-click^='OpenSampleCollection']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
            page.waitForFunction("(s) => { const m=document.querySelector(s); return !!m && m.offsetHeight>0; }", id, new Page.WaitForFunctionOptions().setTimeout(10000));
            waitForAngular(1200);
            return true;
        } catch (Exception e) { problem = "the window did not open" + (shownToasts().isEmpty() ? "" : "; message " + shownToasts()); return false; }
    }

    private boolean hidden(String id) {
        try { page.waitForFunction("(s) => { const m=document.querySelector(s); return !m || m.offsetHeight===0; }", id, new Page.WaitForFunctionOptions().setTimeout(6000)); waitForAngular(500); return true; }
        catch (Exception e) { return false; }
    }

    /** Picture taken while the message of the last {@link #clickOk} was on screen; null when none was shown. */
    public byte[] toastShot;

    /** Clicks OK in the open dialog and returns the message shown, "" when none came. */
    public String clickOk() {
        toastShot = null;
        String fn = GROSSING.equals(screen) ? "IUDGrossing" : SLIDING.equals(screen) ? "IUDSliding" : ISSUE.equals(screen) ? "IUDEssueAndBlock"
                : REPORT_DELIVERY.equals(screen) ? "IUDReportDelivery" : "IUDspecimanCollection";
        watchToasts();
        try { page.locator("button[ng-click^='" + fn + "']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { problem = "OK could not be clicked"; return ""; }
        for (int i = 0; i < 200; i++) {
            Object showing = page.evaluate("() => [...document.querySelectorAll('.toast')].some(t=>t.offsetHeight>0 && +getComputedStyle(t).opacity>0.6)");
            if (Boolean.TRUE.equals(showing)) {
                try { toastShot = page.screenshot(); } catch (Exception ignore) { }
                break;
            }
            page.waitForTimeout(100);
        }
        List<String> t = shownToasts();
        return t.isEmpty() ? "" : String.join(" | ", t).replace("KPJ Portal", "").replaceAll("\\s+", " ").trim();
    }
}
