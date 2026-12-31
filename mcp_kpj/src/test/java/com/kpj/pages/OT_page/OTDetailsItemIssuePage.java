package com.kpj.pages.OT_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OT &gt; <b>OT Details - Item Issue</b> ({@code #/OTDetailsListItemIssue}) - Page Object.
 *
 * <p>The list opens New / Edit ({@code Procedure Details}, eight tabs), Item Issue, Investigation View, Print and File
 * Linking. Dates are picked from the calendar, never typed.</p>
 */
public class OTDetailsItemIssuePage extends BasePage {

    private static final DateTimeFormatter DMY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final String VIS = "const vis=e=>!!e && e.getClientRects().length>0; const norm=s=>(s||'').replace(/\\s+/g,' ').trim();";
    private static final String GRID = "const el=document.querySelector('[ui-view] .ui-grid'); const g=(angular.element(el).controller('uiGrid')||angular.element(el).isolateScope()).grid;";

    /** One row of the list. */
    public static final class Row {
        public final int id, admissionId, patientId;
        public final String mrn, date, from;
        public final boolean inpatient;

        Row(List<?> v) {
            id = number(v.get(0));
            mrn = String.valueOf(v.get(1));
            admissionId = number(v.get(2));
            patientId = number(v.get(3));
            inpatient = Boolean.TRUE.equals(v.get(4));
            date = String.valueOf(v.get(5));
            from = String.valueOf(v.get(6));
        }

        private static int number(Object o) { return o instanceof Number ? ((Number) o).intValue() : 0; }
    }

    private static final String ROW_JS = "r=>[r.id, r.mrno, r.visitadmid||0, r.patientid||0, r.opd_ipd===true||r.opd_ipd===1, r.date||'', r.fromtime||'']";

    public OTDetailsItemIssuePage(Page page) { super(page); }

    // ---- common ------------------------------------------------------------------------------------------------

    /** Wait until the screen has no request in flight. */
    public void idle(int seconds) {
        page.waitForTimeout(400);
        try {
            page.waitForFunction("() => { try{ return angular.element(document.body).injector().get('$http').pendingRequests.filter(r=>!/InternalmsgCount/i.test(r.url)).length===0; }catch(e){ return true; } }",
                    null, new Page.WaitForFunctionOptions().setTimeout(seconds * 1000.0));
        } catch (Exception ignore) { }
        page.waitForTimeout(600);
    }

    private void watchMessages() {
        page.evaluate("() => { document.querySelectorAll('#toast-container .toast').forEach(e=>e.remove()); window.__oiSeen=[]; if(window.__oiObs) window.__oiObs.disconnect();"
                + " const add=()=>document.querySelectorAll('.toast-message, #popup_message').forEach(e=>{ const m=(e.innerText||'').replace(/\\s+/g,' ').trim(); if(m && !window.__oiSeen.includes(m)) window.__oiSeen.push(m); });"
                + " window.__oiObs=new MutationObserver(add); window.__oiObs.observe(document.body,{childList:true,subtree:true,characterData:true}); }");
    }

    private String seen() {
        Object r = page.evaluate("() => (window.__oiSeen||[]).join(' | ')");
        return r == null ? "" : r.toString();
    }

    private String waitMessage(int seconds) {
        for (int i = 0; i < seconds * 4 && seen().isEmpty(); i++) {
            page.waitForTimeout(250);
            Locator ok = page.locator("#popup_ok");
            if (ok.count() > 0 && ok.first().isVisible()) ok.first().click();
        }
        page.waitForTimeout(500);
        return seen();
    }

    private Locator ng(String handler) { return page.locator("[ng-click='" + handler + "']:visible").first(); }

    private void press(String handler) {
        ng(handler).click(new Locator.ClickOptions().setTimeout(15000));
    }

    private Locator model(String model) { return page.locator("[ng-model='" + model + "']:visible").first(); }

    public String value(String model) { return model(model).inputValue().trim(); }

    public String selected(String model) {
        return String.valueOf(model(model).evaluate("s => s.selectedIndex<0 ? '' : s.options[s.selectedIndex].text.trim()"));
    }

    /** Pick the option matching {@code preferred}, else the first real one. Returns its text. */
    public String choose(String model, String preferred) {
        Locator s = model(model);
        for (int i = 0; i < 40 && ((Number) s.evaluate("e => e.options.length")).intValue() < 2; i++) page.waitForTimeout(250);
        Object t = s.evaluate("(e, re) => { const o=[...e.options].filter(x=>x.value && x.text.trim() && !/^-*\\s*select\\s*-*$/i.test(x.text.trim()));"
                + " const p=(re && o.find(x=>new RegExp(re,'i').test(x.text.trim()))) || o[0]; if(!p) return '';"
                + " e.value=p.value; e.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(e).trigger('change'); return p.text.trim(); }", preferred);
        idle(15);
        return String.valueOf(t);
    }

    public void type(String model, String text) {
        Locator box = model(model);
        box.fill(text);
        box.press("Tab");
    }

    /** The visible popup, or "" when none is open. */
    public String popupText() {
        Locator m = page.locator(".modal:visible").last();
        return page.locator(".modal:visible").count() == 0 ? "" : m.innerText().replaceAll("\\s+", " ").trim();
    }

    public void closePopups() {
        for (int i = 0; i < 3 && page.locator(".modal:visible").count() > 0; i++) {
            page.evaluate("() => {" + VIS + " const m=[...document.querySelectorAll('.modal')].filter(vis).pop(); if(!m) return;"
                    + " const b=[...m.querySelectorAll('button')].filter(vis); const c=b.find(x=>/^close$/i.test(norm(x.innerText))) || b.find(x=>norm(x.innerText)==='×'); if(c) c.click(); }");
            page.waitForTimeout(1200);
        }
    }

    // ---- navigation --------------------------------------------------------------------------------------------

    private boolean linkShown() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + VIS + " return [...document.querySelectorAll('a[href]')].some(a=>vis(a) && /^#\\/otdetailslistitemissue$/i.test(a.getAttribute('href')||'')); }"));
    }

    /** OT &gt; OT Details - Item Issue, by menu clicks. */
    public boolean open() {
        try {
            page.waitForFunction("() => window.angular && [...document.querySelectorAll('a')].some(x=>(x.textContent||'').trim()==='OT')",
                    null, new Page.WaitForFunctionOptions().setTimeout(45000));
        } catch (Exception ignore) { }
        for (int attempt = 0; attempt < 4 && !linkShown(); attempt++) {
            page.evaluate("() => {" + VIS + " const a=[...document.querySelectorAll('a')].find(x=>vis(x) && norm(x.textContent)==='OT'); if(a) a.click(); }");
            for (int i = 0; i < 12 && !linkShown(); i++) page.waitForTimeout(250);
        }
        if (!linkShown()) return false;
        page.evaluate("() => {" + VIS + " [...document.querySelectorAll('a[href]')].find(a=>vis(a) && /^#\\/otdetailslistitemissue$/i.test(a.getAttribute('href')||'')).click(); }");
        return waitForList();
    }

    public boolean waitForList() {
        try {
            // this screen can take more than a minute to load the first time
            page.locator("[ng-click='fngetOTScheduleGrid()']:visible").first().waitFor(new Locator.WaitForOptions().setTimeout(180000));
        } catch (Exception e) {
            Object where = page.evaluate("() => { const i=angular.element(document.body).injector(); const s=i.get('$state');"
                    + " return s.current.name+' | pending: '+i.get('$http').pendingRequests.map(r=>r.url.slice(0,60)).join(', ')+' | buttons: '+document.querySelectorAll('[ng-click=\"fngetOTScheduleGrid()\"]').length; }");
            System.out.println("OTDetailsItemIssue: the list did not appear - " + where);
            return false;
        }
        idle(30);
        return page.url().toLowerCase().contains("otdetailslistitemissue");
    }

    // ---- list --------------------------------------------------------------------------------------------------

    /** Walk the calendar of {@code model} to the month of {@code d} and click the day. */
    public boolean pickDate(String model, LocalDate d) {
        Locator box = model(model);
        box.click();
        page.waitForTimeout(500);
        box.evaluate("async (i, a) => { const wait=t=>new Promise(r=>setTimeout(r,t));"
                        + " let w=i.parentElement; while(w && !w.querySelector('._720kb-datepicker-calendar')) w=w.parentElement;"
                        + " const cal=w.querySelector('._720kb-datepicker-calendar');"
                        + " const cur=()=>new Date('1 '+cal.querySelector('._720kb-datepicker-calendar-month').innerText.replace(/\\s+/g,' ').trim());"
                        + " const want=new Date('1 '+a[0]);"
                        + " for(let k=0;k<60 && cur().getTime()!==want.getTime();k++){ cal.querySelector(cur()>want?'._720kb-datepicker-calendar-header-left a':'._720kb-datepicker-calendar-header-right a').click(); await wait(80); }"
                        + " await wait(250);"
                        + " const cell=[...cal.querySelectorAll('._720kb-datepicker-calendar-day')].find(x=>x.getClientRects().length && x.innerText.trim()===a[1] && !/disabled|othermonth/.test(x.className));"
                        + " if(cell) cell.click(); await wait(250); document.body.click(); }",
                new Object[]{d.format(MONTH), String.valueOf(d.getDayOfMonth())});
        idle(15);
        return value(model).equals(d.format(DMY));
    }

    public LocalDate today() { return LocalDate.parse(value("otdetailslist.todate"), DMY); }

    public String search() {
        watchMessages();
        press("fngetOTScheduleGrid()");
        idle(30);
        return seen();
    }

    public List<Row> rows() {
        @SuppressWarnings("unchecked")
        List<List<?>> raw = (List<List<?>>) page.evaluate("() => {" + GRID + " return (g.options.data||[]).map(" + ROW_JS + "); }");
        List<Row> out = new ArrayList<>();
        for (List<?> v : raw) out.add(new Row(v));
        return out;
    }

    /** Page and scroll the grid until the row with this id is drawn, then click {@code css} inside it. */
    private boolean inRow(int id, String css) {
        Object ok = page.evaluate("async a => { const wait=t=>new Promise(r=>setTimeout(r,t));"
                + " const pager=n=>document.querySelector('[ui-view] .ui-grid-pager-'+n);"
                + " const port=document.querySelector('[ui-view] .ui-grid-render-container-body .ui-grid-viewport');"
                + " if(pager('first') && !pager('first').disabled){ pager('first').click(); await wait(800); }"
                + " for(let pg=0;pg<40;pg++){"
                + "  port.scrollTop=0; await wait(400);"
                + "  for(let k=0;k<60;k++){"
                + "   const hit=[...document.querySelectorAll('[ui-view] '+a[1])].find(e=>{ const s=angular.element(e).scope(); return s && s.row && s.row.entity.id===a[0]; });"
                + "   if(hit){ const t=a[2]?hit.querySelector(a[2]):hit; if(!t) return false; t.click(); return true; }"
                + "   if(port.scrollTop+port.clientHeight>=port.scrollHeight-2) break;"
                + "   port.scrollTop+=120; await wait(200); }"
                + "  if(!pager('next') || pager('next').disabled) return false;"
                + "  pager('next').click(); await wait(800); } return false; }",
                new Object[]{id, css.startsWith("select:") ? ".ui-grid-selection-row-header-buttons" : ".ui-grid-render-container-body .ui-grid-row",
                        css.startsWith("select:") ? "" : css});
        return Boolean.TRUE.equals(ok);
    }

    public boolean selectRow(int id) {
        boolean ok = inRow(id, "select:");
        page.waitForTimeout(1000);
        return ok;
    }

    /** Type an MRN in the filter box and search; returns the MRNs listed. */
    public List<String> searchByMrn(String mrn) {
        type("otdetailslist.MRNo", mrn);
        idle(20);
        search();
        List<String> out = new ArrayList<>();
        for (Row r : rows()) out.add(r.mrn);
        return out;
    }

    /** Put a drop-down back on its "-Select-" entry. */
    public void clear(String model) {
        model(model).evaluate("e => { e.selectedIndex=0; e.dispatchEvent(new Event('change',{bubbles:true})); if(window.jQuery) jQuery(e).trigger('change'); }");
        idle(15);
    }

    /** The theatre names of the rows listed. */
    public List<String> theatresListed() {
        @SuppressWarnings("unchecked")
        List<String> out = (List<String>) page.evaluate("() => {" + GRID + " return (g.options.data||[]).map(r=>(r.ottheatrename||'').trim()); }");
        return out;
    }

    /** The value behind the chosen option, digits only. */
    public String chosenId(String model) {
        return String.valueOf(model(model).evaluate("e => e.value.replace(/\\D/g,'')"));
    }

    /** Click Search and return what the screen sent to the server. */
    public String searchRequest() {
        com.microsoft.playwright.Request r = page.waitForRequest(x -> x.url().toLowerCase().contains("/api/otdetails/fetch")
                        && String.valueOf(x.postData()).contains("GRID"),
                new Page.WaitForRequestOptions().setTimeout(40000), () -> press("fngetOTScheduleGrid()"));
        idle(30);
        return String.valueOf(r.postData());
    }

    /** Click the Status box of a row. Returns the message shown, "" for none, null when the row is not listed. */
    public String clickStatus(int id) {
        watchMessages();
        if (!inRow(id, "input[ng-model='row.entity.Status']")) return null;
        String said = waitMessage(10);
        idle(20);
        return said;
    }

    public Boolean statusOf(int id) {
        return (Boolean) page.evaluate("id => {" + GRID + " const r=(g.options.data||[]).find(x=>x.id===id); return r ? !!r.Status : null; }", id);
    }

    public String findPatientPopup() {
        press("openPopupScreen();");
        idle(30);
        String said = popupText();
        closePopups();
        return said;
    }

    // ---- New / Edit --------------------------------------------------------------------------------------------

    private boolean waitForForm() {
        try {
            page.locator("[ng-click='fnIUDOTSchedules()']").first().waitFor(new Locator.WaitForOptions().setTimeout(60000));
        } catch (Exception e) {
            return false;
        }
        idle(40);
        return true;
    }

    public boolean openNew() {
        press("OTDetails()");
        return waitForForm();
    }

    public boolean openEdit(int id) {
        return inRow(id, "#editBtn") && waitForForm();
    }

    /** IPD, MRN, search. Returns the patient name the form shows. */
    public String loadPatient(String mrn) {
        Locator ipd = page.locator("input[ng-model='otdetails.opd_ipd'][value='1']:visible").first();
        if (!ipd.isChecked()) ipd.click();
        model("otdetails.MRNo").fill(mrn);
        press("SearchPatientByMRNo2();");
        for (int i = 0; i < 60 && value("otdetails.FirstName").isEmpty(); i++) page.waitForTimeout(500);
        idle(30);
        return value("otdetails.FirstName");
    }

    public String patientName() { return value("otdetails.FirstName"); }

    public void tab(String name) {
        page.locator(".nav-tabs a:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + name + "\\s*$"))).first().click();
        idle(30);
    }

    private Locator timeBox(String field) {
        return page.locator("timepicker-pop[input-time='otsheetdetails." + field + "'] input[ng-model='inputTime']");
    }

    public String setTime(String field, String time) {
        Locator box = timeBox(field);
        box.fill(time);
        box.press("Tab");
        page.waitForTimeout(400);
        return box.inputValue().trim();
    }

    public String time(String field) { return timeBox(field).inputValue().trim(); }

    /** The screen works Total Minutes out when its box is clicked. */
    public String totalMinutes() {
        model("otsheetdetails.totalhours").click();
        page.waitForTimeout(600);
        return value("otsheetdetails.totalhours");
    }

    /** Open the popup of {@code target}, search, tick the first record; returns its row text. */
    private String tickFirst(String target, String searchHandler, String box) {
        page.locator("[data-target='" + target + "']:visible").first().click();
        page.waitForTimeout(1500);
        page.locator(target + " [ng-click='" + searchHandler + "']").first().click();
        Locator first = page.locator(target + " input[ng-model='" + box + "']").first();
        first.waitFor(new Locator.WaitForOptions().setTimeout(180000));
        idle(30);
        first.check();
        return String.valueOf(first.evaluate("e => (e.closest('tr')||e.parentElement).innerText.replace(/\\s+/g,' ').trim()"));
    }

    private void confirmPopup(String target, String handler) {
        page.locator(target + " [ng-click='" + handler + "']").first().click();
        page.waitForTimeout(2000);
        closePopups();
    }

    /** Text of the data rows shown in a tab. */
    public String tabRows(String paneId) {
        return String.valueOf(page.evaluate("id => {" + VIS + " return [...document.querySelectorAll('#'+id+' tbody tr')].filter(vis).map(r=>norm(r.innerText)).join(' | '); }", paneId));
    }

    public String addProcedure() {
        String name = tickFirst("#getprcdrDtl", "fnSearch()", "PT.isselected");
        confirmPopup("#getprcdrDtl", "fnAdd()");
        return name;
    }

    public String addDoctor() {
        String name = tickFirst("#getDr", "searchdoctor()", "List.isselected");
        confirmPopup("#getDr", "adddoctor()");
        return name;
    }

    public String addStaff() {
        String name = tickFirst("#getStf", "searchstaff()", "List.isselected");
        confirmPopup("#getStf", "EmployeeDetails()");
        return name;
    }

    /** Choose the surgery on every doctor and staff row. */
    public int chooseRowProcedures() {
        return ((Number) page.evaluate("() => {" + VIS + " let n=0; document.querySelectorAll('#docEmpDtls tbody select').forEach(s=>{ if(vis(s) && s.options.length>1){ s.selectedIndex=1; s.dispatchEvent(new Event('change',{bubbles:true})); n++; } }); return n; }")).intValue();
    }

    /** Pick the first template of one Surgery Notes popup. Returns the text the box then holds. */
    public String pickNote(String target, String boxModel) {
        page.locator("[data-target='" + target + "']:visible").first().click();
        page.waitForTimeout(1500);
        page.locator(target + " [ng-click^='SurgeryNotesSearch']").first().click();
        Locator first = page.locator(target + " tbody input[type='checkbox'], " + target + " tbody input[type='radio']").first();
        first.waitFor(new Locator.WaitForOptions().setTimeout(30000));
        first.check();
        page.locator(target + " [ng-click$='SurgeryNotesdescription()']").first().click();
        page.waitForTimeout(2000);
        closePopups();
        return value(boxModel);
    }

    public String addPostInstruction() {
        String chosen = choose("PostInstruction.postinstructionid", null);
        if (chosen.isEmpty()) return "";
        press("AddPostInstruction()");
        page.waitForTimeout(1500);
        return chosen;
    }

    /** Tick up to three checklist lines (line, admitting nurse, OT nurse) and choose both nurses. */
    public int fillPreoperative() {
        page.locator("#Preoperative input[ng-model='pre.isselected']").first().waitFor(new Locator.WaitForOptions().setTimeout(30000));
        int lines = ((Number) page.evaluate("() => { const rows=[...document.querySelectorAll('#Preoperative input[ng-model=\"pre.isselected\"]')].slice(0,3);"
                + " rows.forEach(c=>{ const r=c.closest('tr'); if(!c.checked) c.click(); ['pre.addbynurse','pre.OTNurse'].forEach(m=>{ const b=r.querySelector('input[ng-model=\"'+m+'\"]'); if(b && !b.checked) b.click(); }); }); return rows.length; }")).intValue();
        choose("otsheetdetails.admittingnurseid", null);
        choose("otsheetdetails.otnurseid", null);
        return lines;
    }

    public int tickedPreoperative() {
        return page.locator("#Preoperative input[ng-model='pre.isselected']:checked").count();
    }

    public int tickSignIn() {
        Locator boxes = page.locator("#SurgicalchkLst2 input[ng-model='SL3.status']");
        boxes.first().waitFor(new Locator.WaitForOptions().setTimeout(30000));
        int n = Math.min(6, boxes.count());
        for (int i = 0; i < n; i++) boxes.nth(i).check();
        return n;
    }

    public int tickedSignIn() { return page.locator("#SurgicalchkLst2 input[ng-model='SL3.status']:checked").count(); }

    public void addDiagnosis(String code) {
        Locator box = model("PreInstruction.DiagnosisCodeId");
        box.click();
        box.pressSequentially(code, new Locator.PressSequentiallyOptions().setDelay(150));
        Locator hit = page.locator("li.auto-complete-item:visible, ul:visible li:visible")
                .filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + code + "\\s*:"))).first();
        hit.click(new Locator.ClickOptions().setTimeout(20000));
        page.waitForTimeout(1000);
        press("AddPreInstruction()");
        page.waitForTimeout(1500);
    }

    /** Press Save and return the message. */
    public String save() {
        watchMessages();
        press("fnIUDOTSchedules()");
        String said = waitMessage(40);
        idle(30);
        return said;
    }

    public void backFromForm() {
        press("BackPage()");
        waitForList();
    }

    // ---- Item Issue --------------------------------------------------------------------------------------------

    public boolean openItemIssue(int id) {
        if (!inRow(id, "#ItemIssueid")) return false;
        try {
            // the first opening of this screen can take more than a minute
            page.locator("#txtServiceName").waitFor(new Locator.WaitForOptions().setTimeout(180000));
        } catch (Exception e) {
            return false;
        }
        idle(60);
        return true;
    }

    /** Choose a source radio (1 Indent Number, 2 Without Indent, 9 Purchase Request), press its button, read the popup. */
    public String sourcePopup(String radio, String handler) {
        page.locator("input[ng-model='IssueToStore.IndentNumber'][value='" + radio + "']:visible").first().click();
        page.waitForTimeout(1500);
        Locator button = ng(handler);
        if (button.isDisabled()) return "";
        button.click();
        idle(30);
        String said = popupText();
        closePopups();
        return said;
    }

    /** Get Items: search, tick the item and its first batch, OK, quantity 1. Returns false when it is not in the issue list. */
    public boolean addThroughGetItems(String item) {
        page.locator("input[ng-model='IssueToStore.IndentNumber'][value='2']:visible").first().click();
        page.waitForTimeout(1500);
        press("OpenGrndetailsList();");
        idle(40);
        Locator popup = page.locator(".modal:visible").last();
        popup.locator("[ng-click='CommonSearch();']:visible").first().click();
        idle(90);
        // the second column filter is Item Name
        popup.locator("input[ng-model='colFilter.term']:visible").nth(1).fill(item);
        page.waitForTimeout(1500);
        popup.locator(".ui-grid-row input[type='checkbox']:visible").first().click(new Locator.ClickOptions().setTimeout(60000));
        idle(60);
        popup.locator("input[ng-model='List.IsSelected']:visible").first().click(new Locator.ClickOptions().setTimeout(60000));
        idle(30);
        Locator picked = popup.locator("input[ng-model='Itm.IsSelected']:visible").first();
        if (picked.count() > 0 && !picked.isChecked()) picked.click();
        popup.locator("[ng-click='OKClick();']:visible").first().click();
        idle(60);
        closePopups();
        Locator row = page.locator("table tbody tr:visible").filter(new Locator.FilterOptions().setHasText(item)).first();
        if (row.count() == 0) return false;
        Locator qty = row.locator("input[ng-model='Itm.unitqty']:visible").first();
        qty.fill("1");
        qty.press("Tab");
        idle(20);
        return true;
    }

    /** Open a source popup, press its search and count the records that can be ticked. -1 when no popup opens. */
    public int sourceRecords(String radio, String handler) {
        page.locator("input[ng-model='IssueToStore.IndentNumber'][value='" + radio + "']:visible").first().click();
        page.waitForTimeout(1500);
        press(handler);
        idle(40);
        if (page.locator(".modal:visible").count() == 0) return -1;
        Locator popup = page.locator(".modal:visible").last();
        popup.locator("[ng-click='SearchIndentItem()']:visible").first().click();
        idle(60);
        page.waitForTimeout(2000);
        int n = popup.locator("tbody input[type='checkbox']:visible, .ui-grid-row input[type='checkbox']:visible").count();
        closePopups();
        return n;
    }

    /** Add one unit of {@code item} to the issue list. Returns false when the item is not offered or not added. */
    public boolean addItem(String item) {
        Locator box = page.locator("#txtServiceName");
        box.click();
        box.pressSequentially(item, new Locator.PressSequentiallyOptions().setDelay(100));
        Locator hit = page.locator("li.auto-complete-item:visible").filter(new Locator.FilterOptions().setHas(page.locator("[data-name='" + item + "']"))).first();
        try {
            hit.click(new Locator.ClickOptions().setTimeout(30000));
        } catch (Exception e) {
            return false;
        }
        idle(20);
        Locator qty = model("IssueToStore.IssuedQuantity");
        qty.fill("1");
        qty.press("Enter");
        idle(30);
        return page.locator("table tbody tr:visible").filter(new Locator.FilterOptions().setHasText(item)).count() > 0;
    }

    /** Save the issue. Returns "message [transaction number]". */
    public String saveIssue() {
        watchMessages();
        // the Patient Issue Report opens in a new tab after Save; keep its address instead of opening the tab
        page.evaluate("() => { window.__oiOpen=window.open; window.__oiUrl=''; window.open=u=>{ window.__oiUrl=u; return null; }; }");
        Response r = page.waitForResponse(x -> x.url().toLowerCase().contains("/api/issuetostore/iud"),
                new Page.WaitForResponseOptions().setTimeout(60000), () -> {
                    press("IUDSave($event);");
                    page.waitForTimeout(2000);
                    Locator ok = page.locator("#popup_ok");
                    if (ok.count() > 0 && ok.first().isVisible()) ok.first().click();
                });
        Matcher no = Pattern.compile("\"TransNo\":\"([^\"]+)\"").matcher(r.text());
        String said = waitMessage(30);
        idle(30);
        issueReport = String.valueOf(page.evaluate("() => { window.open=window.__oiOpen; return window.__oiUrl||''; }"));
        return said + (no.find() ? " [" + no.group(1) + "]" : "");
    }

    private String issueReport = "";

    /** Download the report that Save asked to open. Returns "address | status content-type bytes", or "". */
    public String issueReport() {
        if (issueReport.isEmpty()) return "";
        return issueReport + " | " + download(issueReport);
    }

    private String download(String url) {
        // downloaded by the browser itself, with the signed-in session
        return String.valueOf(page.evaluate("async u => { const r=await fetch(u); const b=await r.arrayBuffer();"
                + " return r.status+' '+(r.headers.get('content-type')||'')+' '+b.byteLength+' bytes'; }", url));
    }

    public void backFromIssue() {
        press("closeForm();");
        waitForList();
    }

    // ---- Investigation View / Print / File Linking -------------------------------------------------------------

    /** How many investigation reports the server holds for this row's patient (asked with the correct patient ID). */
    public int reportsHeld(Row row) {
        return ((Number) page.evaluate("async a => { const $http=angular.element(document.body).injector().get('$http');"
                        + " const r=await $http.post('/api/EMR/FetchEMRInvestigationView',{ExecFlag:'GetEMRInvestigationView',VisitAdmissionId:a[0],opd_ipd:a[1],patientid:a[2]});"
                        + " return Array.isArray(r.data)?r.data.length:0; }",
                new Object[]{row.admissionId, row.inpatient ? 1 : 0, row.patientId})).intValue();
    }

    /** Result of opening Investigation View for the selected row. */
    public static final class Investigation {
        public String request = "";
        public int shown;
        public final List<String> tabs = new ArrayList<>();
    }

    public Investigation investigationView() {
        Investigation out = new Investigation();
        Response r = page.waitForResponse(x -> x.url().toLowerCase().contains("fetchemrinvestigationview"),
                new Page.WaitForResponseOptions().setTimeout(40000), () -> press("ViewInvestigation()"));
        out.request = String.valueOf(r.request().postData());
        idle(30);
        Locator popup = page.locator(".modal:visible").last();
        for (String tab : new String[]{"Pathology", "Radiology", "Parameter", "Cumulative"}) {
            Locator a = popup.locator("a:visible").filter(new Locator.FilterOptions().setHasText(Pattern.compile("^\\s*" + tab + "\\s*$"))).first();
            if (a.count() == 0) continue;
            a.click();
            idle(20);
            out.tabs.add(tab);
            if (tab.equals("Pathology") || tab.equals("Radiology")) {
                out.shown += popup.locator(".tab-pane.active tbody tr:visible").count();
            }
        }
        return out;
    }

    /** Press Print and download the report it would open. Returns "status content-type bytes". */
    public String print() {
        page.evaluate("() => { window.__oiOpen=window.open; window.__oiUrl=''; window.open=u=>{ window.__oiUrl=u; return null; }; }");
        press("printOtReport()");
        page.waitForTimeout(1500);
        String url = String.valueOf(page.evaluate("() => { window.open=window.__oiOpen; return window.__oiUrl; }"));
        if (url.isEmpty()) return "";
        return download(url);
    }

    public boolean openFileLinking() {
        press("ViewFileLinking()");
        try {
            page.locator("[ng-click='fnSaveFilesonServer();']").first().waitFor(new Locator.WaitForOptions().setTimeout(60000));
        } catch (Exception e) {
            return false;
        }
        idle(20);
        return page.url().toLowerCase().contains("filelinking");
    }

    /** On File Linking: attach a small PDF, Add, Submit. Returns "rows added | message". */
    public String uploadFile() {
        choose("filelinkings.FileCategoryID", null);
        byte[] pdf = ("%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n"
                + "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF\n").getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        page.locator("input[type='file']").first().setInputFiles(new com.microsoft.playwright.options.FilePayload("qa-auto-file.pdf", "application/pdf", pdf));
        page.waitForTimeout(1500);
        model("filelinkings.documentname").fill("QA auto scan");
        model("filelinkings.FileName").fill("qa-auto-file");
        page.locator("[ng-click^='AddFileDetails']:visible").first().click();
        page.waitForTimeout(2000);
        watchMessages();
        press("fnSaveFilesonServer();");
        String said = waitMessage(60);
        idle(30);
        return said;
    }

    public boolean back() {
        press("BackForm()");
        idle(30);
        return !page.url().toLowerCase().contains("otdetailslistitemissue");
    }
}
