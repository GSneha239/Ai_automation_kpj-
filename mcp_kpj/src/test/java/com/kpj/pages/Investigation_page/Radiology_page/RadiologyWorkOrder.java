package com.kpj.pages.Investigation_page.Radiology_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;

/**
 * Investigation &gt; Radiology &gt; <b>Radiology Work Order</b> — Page Object.
 *
 * <p>Two parts: the <b>list</b> screen (date range, Reg. Type, Search — List of Orders / Test grids),
 * and the <b>Add</b> form reached via <b>New</b>: MRN search → sometimes a <b>Mark Visit</b> chain
 * (model prefix {@code VisitBill.}, distinct from Accept Radiology Order's own Mark Visit which uses
 * {@code RadiologyAcceptanceRejection.}) → <b>Services</b> popup (search, tick, Add) → row and form
 * Priority → <b>Submit</b> → a "Do you want to save charges?" confirmation → success toast.</p>
 */
public class RadiologyWorkOrder extends BasePage {

    public RadiologyWorkOrder(Page page) { super(page); }

    private static final String L = "RadiologyWorkOrderSearch.";   // guessed list-filter prefix; selectors below match by ng-model text, not this constant
    private static final String M = "VisitBill.";                  // Mark Visit dialog's model prefix on THIS screen

    public String lastMenu = "", lastRoute = "", lastDates = "", lastSearch = "", lastRows = "",
            lastNew = "", lastMrnSearch = "", lastMarkVisitPrompt = "", lastMarkVisit = "",
            lastMarkVisitClick = "", lastServiceAdd = "", lastPriority = "", lastSubmit = "",
            lastDialogs = "", lastTestSelect = "", lastReschedule = "", lastRescheduleFill = "",
            lastRescheduleSave = "";
    public boolean toastFromObserver = false;

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const topDialog=()=>[...document.querySelectorAll("
          + "  '.modal,.modal-content,[role=dialog],.sweet-alert')].filter(vis).pop();"
          + "const setEl=(e,v)=>{ if(!e) return '(no-field)'; e.focus(); e.value=v;"
          + "  try{ const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(v); c.$render(); } }catch(err){}"
          + "  e.dispatchEvent(new Event('input',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('change',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('blur',{bubbles:true}));"
          + "  return e.value; };";

    /** Record and accept native dialogs, so a window.confirm cannot stall the run unseen. */
    public void captureDialogs() {
        page.onDialog(d -> {
            lastDialogs += (lastDialogs.isEmpty() ? "" : " ;; ") + d.type() + ": \"" + d.message() + "\"";
            try { d.accept(); } catch (Exception ignore) { }
        });
    }

    // ---- navigation --------------------------------------------------------

    public boolean navigateViaMenu(String baseUrl) {
        try { page.waitForFunction("() => window.angular", null,
                new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }

        Object href = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            expandMenuEntry(null, "^\\s*investigation\\s*$");
            expandMenuEntry("^\\s*investigation\\s*$", "^\\s*radiology\\s*$");
            final String leafJs = "() => {" + JS
                    + " const a=[...document.querySelectorAll('a[href]')].filter(vis)"
                    + "   .find(x=>/^\\s*radiology\\s*work\\s*order\\s*$/i.test(norm(x.textContent)));"
                    + " if(!a) return ''; a.id='__rwoMenu'; return a.getAttribute('href')||''; }";
            href = page.evaluate(leafJs);
            lastMenu = describeMenu();
            if (href != null && !href.toString().isEmpty()) break;
            page.waitForTimeout(1500);
        }
        lastRoute = href == null ? "" : href.toString();
        if (!lastRoute.isEmpty()) {
            try { page.locator("#__rwoMenu").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("RadiologyWorkOrder.nav: " + e.getMessage().split("\n")[0]); }
            page.evaluate("() => { const e=document.getElementById('__rwoMenu'); if(e) e.removeAttribute('id'); }");
            waitForAngular(3500);
        }
        if (!onScreen()) {
            try { page.evaluate("() => { { const l = document.createElement('a'); l.href = '#' + String('/RadiologyWorkOrder').replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } }"); }
            catch (Exception ignore) { }
            waitForAngular(4500);
        }
        return onScreen();
    }

    private String describeMenu() {
        Object r = page.evaluate("() => {" + JS
                + " return [...new Set([...document.querySelectorAll('a')].filter(vis)"
                + "   .map(a=>norm(a.textContent)+' -> '+(a.getAttribute('href')||''))"
                + "   .filter(t=>t.length>4 && t.length<70))].slice(0,140).join('\\n'); }");
        return r == null ? "" : r.toString();
    }

    public boolean onScreen() {
        String u = page.url().toLowerCase();
        int h = u.indexOf('#');
        return h >= 0 && u.substring(h).contains("radiologyworkorder") && !u.substring(h).contains("add-");
    }

    public boolean onAddScreen() {
        String u = page.url().toLowerCase();
        int h = u.indexOf('#');
        return h >= 0 && u.substring(h).contains("add-radiologyworkorder");
    }

    // ---- list screen --------------------------------------------------------

    /** Widen Reg. Type to "All" (it defaults to OPD, hiding IPD orders) and set the date range. */
    public String enterDateRange(String from, String to) {
        String r1 = typeDate("From", from);
        String r2 = typeDate("To", to);
        lastDates = "FromDate=" + r1 + " | ToDate=" + r2;
        page.evaluate("() => {" + JS
                + " const rs=[...document.querySelectorAll(\"input[type=radio]\")].filter(vis)"
                + "   .filter(r=>/opdipd|regtype/i.test(r.getAttribute('ng-model')||''));"
                + " const all=rs.find(r=>/^\\s*all\\s*$/i.test(norm((r.closest('label')||r.parentElement||{}).textContent)));"
                + " if(all && !all.checked) all.click(); }");
        waitForAngular(500);
        System.out.println("RadiologyWorkOrder: " + lastDates);
        return lastDates;
    }

    private String typeDate(String which, String value) {
        Object got = page.evaluate("(a) => {" + JS
                + " const boxes=[...document.querySelectorAll('input[placeholder=\"dd/MM/yyyy\"]')].filter(vis);"
                + " const idx = a[0]==='From' ? 0 : 1;"
                + " const e = boxes[idx]; if(!e) return '(no date field)';"
                + " return setEl(e, a[1]); }", java.util.List.of(which, value));
        waitForAngular(400);
        // No deliberate click-to-open calendar happens here (the value is set through the model
        // directly), so dismissDatePicker()'s corner click has nothing to dismiss and is skipped — on
        // this screen that stray click at (2,2) landed on the "Show / hide menu" toggle instead.
        return got == null ? "" : got.toString();
    }

    public boolean datesEntered(String from, String to) {
        return lastDates != null && lastDates.contains("FromDate=" + from) && lastDates.contains("ToDate=" + to);
    }

    public String clickSearch() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/^\\s*search\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(3000);
        lastSearch = "clicked Search -> " + rowCount() + " order(s)";
        System.out.println("RadiologyWorkOrder: " + lastSearch);
        return lastSearch;
    }

    /**
     * Count real rows — the <b>List of Orders</b> grid ({@code grid1}) stays empty on this screen even
     * when the search clearly found records; the records actually render in the <b>Test</b> grid
     * ({@code grid2}), confirmed live (a search for 14/12/2025–14/12/2026 showed 0 in List of Orders'
     * own table but 8+ real rows in Test). So {@code grid1} is checked first and {@code grid2} is the
     * fallback, since that is where the data has reliably been found.
     */
    public int rowCount() {
        Object n = page.evaluate("() => {" + JS
                + " const count=(id)=>{ const g=document.getElementById(id); if(!g) return 0;"
                + "   return [...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')]"
                + "     .filter(vis).filter(r=>norm(r.textContent)).length; };"
                + " const g1=count('grid1'); return g1>0? g1 : count('grid2'); }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    public String describeRows() {
        Object r = page.evaluate("() => {" + JS
                + " const rowsOf=(id)=>{ const g=document.getElementById(id); if(!g) return [];"
                + "   return [...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')]"
                + "     .filter(vis).map(x=>norm(x.textContent)).filter(t=>t); };"
                + " let rows=rowsOf('grid1'), which='List of Orders';"
                + " if(!rows.length) { rows=rowsOf('grid2'); which='Test'; }"
                + " return rows.length+' '+which+' row(s)'+(rows.length? ': '+rows.slice(0,2)"
                + "   .map(t=>t.slice(0,110)).join('  ;;  ') : ''); }");
        lastRows = r == null ? "" : r.toString();
        return lastRows;
    }

    // ---- New / add form -----------------------------------------------------

    public String clickNew() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/AddRadWorkOrder/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2500);
        lastNew = onAddScreen() ? "opened " + page.url() : "did NOT reach the add form (" + page.url() + ")";
        System.out.println("RadiologyWorkOrder: " + lastNew);
        return lastNew;
    }

    /** Type the MRN and click the search (magnifying-glass) icon next to the field. */
    public String enterMrnAndSearch(String mrn) {
        Object r = page.evaluate("(v) => {" + JS
                + " const e=document.querySelector(\"input[ng-model='RadWorkOrder.MRNO']\");"
                + " if(!e) return '(no MRN field)';"
                + " return setEl(e, v); }", mrn);
        waitForAngular(300);
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/SearchPatientByMRNo/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2500);
        lastMrnSearch = "typed MRN=" + r + "; searched";
        System.out.println("RadiologyWorkOrder: " + lastMrnSearch);
        return lastMrnSearch;
    }

    public boolean patientAttached() {
        Object has = page.evaluate("() => {" + JS
                + " return /gender\\s*:/i.test(norm(document.body.textContent)); }");
        return Boolean.TRUE.equals(has);
    }

    /**
     * If the "Todays Visit of this Patient is Not Mark" confirmation appears, answer Yes and fill the
     * Mark Visit dialog (Department — tried in turn until one offers a Sub Department, like Accept
     * Radiology Order's own chain — Sub Department, Doctor, Patient Source), then click Mark Visit.
     * Returns a description of what happened; if no prompt appeared, says so and does nothing else.
     */
    public String handleMarkVisitIfAsked() {
        Object promptText = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '';"
                + " return /not\\s*mark/i.test(norm(d.textContent)) ? norm(d.textContent).slice(0,120) : ''; }");
        String prompt = promptText == null ? "" : promptText.toString();
        if (prompt.isEmpty()) {
            lastMarkVisitPrompt = "(no Mark Visit prompt appeared — the patient's visit was already marked)";
            return lastMarkVisitPrompt;
        }
        lastMarkVisitPrompt = "prompted: \"" + prompt + "\"";
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const y=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/^yes$/i.test(norm(x.textContent)));"
                + " if(y) y.click(); }");
        waitForAngular(2500);

        // Department: try each real option until Sub Department gets real options, same approach as
        // Accept Radiology Order's fillMarkVisit() (its own Mark Visit uses a different model prefix).
        String deptModel = M + "DepartmentID", subModel = M + "SubDepartmentID";
        Object listed = page.evaluate("(m) => {" + JS
                + " const e=[...document.querySelectorAll(\"select[ng-model='\"+m+\"']\")].filter(vis)[0];"
                + " if(!e) return [];"
                + " return [...e.options].map((o,i)=>({o,i}))"
                + "   .filter(x=>x.o.value && !/^-*\\s*select/i.test(norm(x.o.text)))"
                + "   .map(x=>x.i+'|'+norm(x.o.text)); }", deptModel);
        java.util.List<String> cands = new java.util.ArrayList<>();
        if (listed instanceof java.util.List) for (Object o : (java.util.List<?>) listed) cands.add(o.toString());
        String dept = "", sub = "";
        int tried = 0;
        for (String cand : cands) {
            tried++;
            int idx = Integer.parseInt(cand.substring(0, cand.indexOf('|')));
            page.evaluate("(a) => {" + JS
                    + " const e=[...document.querySelectorAll(\"select[ng-model='\"+a[0]+\"']\")].filter(vis)[0]; if(!e) return;"
                    + " e.selectedIndex=a[1];"
                    + " e.dispatchEvent(new Event('change',{bubbles:true}));"
                    + " try{ angular.element(e).triggerHandler('change'); }catch(err){} }",
                    java.util.List.of(deptModel, idx));
            boolean hasSub = false;
            for (int t = 0; t < 6 && !hasSub; t++) {
                page.waitForTimeout(500);
                Object n = page.evaluate("(m) => {" + JS
                        + " const e=[...document.querySelectorAll(\"select[ng-model='\"+m+\"']\")].filter(vis)[0];"
                        + " return e? [...e.options].filter(o=>o.value && !/^-*\\s*select/i.test(norm(o.text))).length : 0; }", subModel);
                hasSub = n instanceof Number && ((Number) n).intValue() > 0;
            }
            if (hasSub) {
                dept = cand.substring(cand.indexOf('|') + 1) + " [" + cands.size() + " options; tried " + tried + "]";
                sub = pick(subModel, "Sub Department");
                break;
            }
        }
        if (sub.isEmpty()) {
            dept = cands.isEmpty() ? "(no Department list)" : "(" + tried + " departments tried, none offers a Sub Department)";
            sub = "(not filled)";
        }
        String doc = pick(M + "DoctorID", "Doctor");
        String src = pick(M + "PatientSourceID", "Patient Source");
        lastMarkVisit = "Department=" + dept + " | SubDepartment=" + sub + " | Doctor=" + doc + " | PatientSource=" + src;
        waitForAngular(500);
        System.out.println("RadiologyWorkOrder: mark visit -> " + lastMarkVisit);

        page.evaluate("() => {" + JS
                + " const d=topDialog();"
                + " const b=[...(d? d.querySelectorAll('button,a') : [])].filter(vis)"
                + "   .find(x=>/^\\s*mark\\s*visit\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        waitForAngular(3000);
        Object stillOpen = page.evaluate("() => {" + JS + " return !!topDialog(); }");
        lastMarkVisitClick = Boolean.TRUE.equals(stillOpen)
                ? "clicked Mark Visit — a dialog still remains on screen" : "clicked Mark Visit — no dialog remains";
        System.out.println("RadiologyWorkOrder: " + lastMarkVisitClick);
        return lastMarkVisitPrompt + " | " + lastMarkVisit + " | " + lastMarkVisitClick;
    }

    public boolean markVisitHandled() {
        if (lastMarkVisitPrompt.startsWith("(no Mark Visit")) return true;   // nothing was needed
        return lastMarkVisit != null && !lastMarkVisit.contains("(not filled)")
                && lastMarkVisitClick != null && lastMarkVisitClick.contains("no dialog remains");
    }

    private String pick(String model, String what) {
        Object r = page.evaluate("(m) => {" + JS
                + " const e=[...document.querySelectorAll(\"select[ng-model='\"+m+\"']\")].filter(vis)[0];"
                + " if(!e) return '(no dropdown '+m+')';"
                + " const reals=[...e.options].map((o,i)=>({o,i}))"
                + "   .filter(x=>x.o.value && !/^-*\\s*select/i.test(norm(x.o.text)));"
                + " if(!reals.length) return '(the list has no real option)';"
                + " e.selectedIndex=reals[0].i;"
                + " e.dispatchEvent(new Event('change',{bubbles:true}));"
                + " try{ angular.element(e).triggerHandler('change'); }catch(err){}"
                + " return norm((e.options[e.selectedIndex]||{}).text)+' ['+reals.length+' options]'; }",
                model);
        waitForAngular(600);
        return r == null ? "" : r.toString();
    }

    // ---- Services dialog ------------------------------------------------------

    public String lastServiceNameFilter = "";

    /** Open the Services dialog, type {@code nameFilter} into Name, click Search, tick the first row, click Add. */
    public String addFirstService(String nameFilter) {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/fnIUDServices/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2000);
        Object nameSet = page.evaluate("(v) => {" + JS
                + " const d=topDialog(); if(!d) return '(no Services dialog)';"
                + " const e=d.querySelector(\"input[ng-model='Services.ServiceName']\");"
                + " return e? setEl(e, v) : '(no Name field)'; }", nameFilter);
        waitForAngular(400);
        lastServiceNameFilter = "typed Name=" + nameSet;
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/fnSearch\\(\\)/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2500);
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '(no Services dialog)';"
                + " const tables=[...d.querySelectorAll('table')];"
                + " const big=tables.sort((a,b)=>b.rows.length-a.rows.length)[0];"
                + " if(!big) return '(no results table)';"
                + " const row=[...big.querySelectorAll('tr')][1];"
                + " if(!row) return '(the results table is empty)';"
                + " const cb=row.querySelector('input[type=checkbox]');"
                + " if(!cb) return '(first row has no checkbox)';"
                + " if(!cb.checked) cb.click();"
                + " return 'ticked: '+norm(row.textContent).slice(0,100); }");
        waitForAngular(500);
        String ticked = r == null ? "" : r.toString();
        if (ticked.startsWith("(")) { lastServiceAdd = ticked; return lastServiceAdd; }
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/fnAdd\\(\\)/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2000);
        Object closed = page.evaluate("() => {" + JS + " return !topDialog(); }");
        lastServiceAdd = lastServiceNameFilter + " -> " + ticked + " -> clicked Add -> dialog "
                + (Boolean.TRUE.equals(closed) ? "closed" : "still open");
        System.out.println("RadiologyWorkOrder: " + lastServiceAdd);
        return lastServiceAdd;
    }

    public boolean serviceAdded() {
        return lastServiceAdd != null && lastServiceAdd.contains("-> ticked:") && lastServiceAdd.contains("closed");
    }

    public int serviceRowCount() {
        Object n = page.evaluate("() => {" + JS
                + " const tbl=[...document.querySelectorAll('table')].find(t=>"
                + "   [...t.querySelectorAll('th')].some(th=>/service\\s*code/i.test(norm(th.textContent))));"
                + " if(!tbl) return 0;"
                + " return Math.max(0, tbl.querySelectorAll('tr').length-1); }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** Pick the first real option in the row's own Priority select and the form-level Priority select. */
    public String selectPriority() {
        String row = pick("Pay.priorityid", "row Priority");
        String form = pick("RadWorkOrder.Priority", "Priority");
        lastPriority = "RowPriority=" + row + " | FormPriority=" + form;
        System.out.println("RadiologyWorkOrder: " + lastPriority);
        return lastPriority;
    }

    public boolean priorityOk() {
        return lastPriority != null && !lastPriority.contains("(no dropdown") && !lastPriority.contains("(the list has no real option)");
    }

    // ---- submit --------------------------------------------------------------

    /** Click Submit; if a "Do you want to save charges?" confirmation appears, answer Yes; return the toast. */
    public String clickSubmitAndGetToast() {
        page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                + " document.querySelectorAll('#toast-container .toast,.toast-message,.toast')"
                + "   .forEach(t=>t.remove());"
                + " window.__rwoSeen = [];"
                + " if(window.__rwoObs) window.__rwoObs.disconnect();"
                + " window.__rwoObs = new MutationObserver(ms=>{"
                + "   for(const m of ms){ for(const n of m.addedNodes){"
                + "     if(n.nodeType!==1) continue;"
                + "     const t=(n.textContent||'').replace(/\\s+/g,' ').trim();"
                + "     const cls=String(n.className||'');"
                + "     if(t && t.length<220 && /toast|alert|jAlert|sweet/i.test(cls+' '+n.id))"
                + "       window.__rwoSeen.push(t.slice(0,160)); } } });"
                + " window.__rwoObs.observe(document.body,{childList:true,subtree:true}); }");

        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/fnIUDRadiologyWorkOrder/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2500);

        Object confirmText = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '';"
                + " return /save\\s*charges/i.test(norm(d.textContent)) ? norm(d.textContent).slice(0,100) : ''; }");
        String confirm = confirmText == null ? "" : confirmText.toString();
        if (!confirm.isEmpty()) {
            page.evaluate("() => {" + JS
                    + " const d=topDialog(); if(!d) return;"
                    + " const y=[...d.querySelectorAll('button,a')].filter(vis)"
                    + "   .find(x=>/^yes$/i.test(norm(x.textContent)));"
                    + " if(y) y.click(); }");
            waitForAngular(3000);
        }
        lastSubmit = confirm.isEmpty() ? "clicked Submit — no confirmation appeared"
                : "clicked Submit — confirmed \"" + confirm + "\" with Yes";

        String toast = "";
        long deadline = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < deadline && toast.isEmpty()) {
            Object now = page.evaluate("() => {" + JS
                    + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis)"
                    + "   .map(x=>norm(x.textContent)).filter(x=>x);"
                    + " return t.length? t[0] : ''; }");
            toast = now == null ? "" : now.toString();
            if (toast.isEmpty()) page.waitForTimeout(400);
        }
        String seen = "";
        try {
            Object s = page.evaluate("() => { const a=window.__rwoSeen||[];"
                    + " if(window.__rwoObs) window.__rwoObs.disconnect();"
                    + " return a.length? a.slice(0,4).join(' ;; ') : ''; }");
            seen = s == null ? "" : s.toString();
        } catch (Exception ignore) { }
        if (toast.isEmpty() && !seen.isEmpty()) {
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("[^A-Za-z0-9]*(?:KPJ Portal)?\\s*([A-Za-z][^;]{3,120})").matcher(seen);
            if (m.find()) { toast = m.group(1).trim(); toastFromObserver = true; }
        }
        toast = toast.replaceAll("^[^A-Za-z0-9]+", "").replaceAll("^KPJ\\s*Portal\\s*", "").trim();
        System.out.println("RadiologyWorkOrder: " + lastSubmit + " toast=\"" + toast + "\"");
        return toast;
    }

    public static boolean isSuccess(String toast) {
        if (toast == null || toast.isBlank()) return false;
        String t = toast.toLowerCase();
        if (t.contains("please") || t.contains("error")) return false;
        return t.contains("success") || t.contains("saved");
    }

    // ---- list screen: select a Test and Reschedule it ------------------------

    /**
     * Select the first row of the <b>Test</b> grid.
     *
     * <p>A plain DOM click on the row does not register as a real ui-grid selection here (the
     * Reschedule button stays enabled either way, but answers "Please select Test To Reschedule!" if
     * nothing was really selected) — so the row's own Angular scope is used to call
     * {@code grid.api.selection.selectRow(row.entity)} directly, which is what a real click ultimately
     * triggers.</p>
     */
    public String selectFirstTestRow() {
        Object r = page.evaluate("() => {" + JS
                + " const g=document.getElementById('grid2'); if(!g) return '(no Test grid)';"
                + " const rows=[...g.querySelectorAll('.ui-grid-render-container-body .ui-grid-canvas .ui-grid-row')].filter(vis);"
                + " if(!rows.length) return '(the Test grid is empty)';"
                + " const rowScope=angular.element(rows[0]).scope();"
                + " if(!rowScope || !rowScope.grid || !rowScope.row) return '(could not reach the row grid scope)';"
                + " rowScope.grid.api.selection.selectRow(rowScope.row.entity);"
                + " rowScope.$apply();"
                + " return 'selected: '+norm(rows[0].textContent).slice(0,110); }");
        waitForAngular(900);
        lastTestSelect = r == null ? "" : r.toString();
        System.out.println("RadiologyWorkOrder: " + lastTestSelect);
        return lastTestSelect;
    }

    public boolean testRowSelected() {
        return lastTestSelect != null && lastTestSelect.startsWith("selected:");
    }

    /** Click <b>Reschedule</b> ({@code OpenReshedule()}) and report whether the dialog opened. */
    public String clickReschedule() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button')].filter(vis)"
                + "   .find(x=>/OpenReshedule/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.click(); }");
        waitForAngular(2500);
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog();"
                + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis).map(x=>norm(x.textContent))[0];"
                + " if(d && /reschedule/i.test(norm(d.textContent))) return 'the Reschedule dialog opened';"
                + " if(t) return 'no dialog opened — the screen answered: \"'+t+'\"';"
                + " return 'no dialog opened and no message appeared'; }");
        lastReschedule = r == null ? "" : r.toString();
        System.out.println("RadiologyWorkOrder: " + lastReschedule);
        return lastReschedule;
    }

    public boolean rescheduleDialogOpen() {
        return lastReschedule != null && lastReschedule.startsWith("the Reschedule dialog opened");
    }

    /** In the Reschedule dialog: pick the first clickable day on the calendar and type the Remark. */
    public String fillRescheduleDialog(String remark) {
        Object day = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '(no dialog on screen)';"
                + " const btn=[...d.querySelectorAll('button,a,span')].filter(vis)"
                + "   .find(x=>(x.getAttribute('ng-click')||'')==='setDatepickerDay(item)');"
                + " if(!btn) return '(no selectable day on the calendar)';"
                + " btn.click();"
                + " return 'picked day '+norm(btn.textContent); }");
        waitForAngular(700);
        Object rem = page.evaluate("(v) => {" + JS
                + " const d=topDialog(); if(!d) return '(no dialog on screen)';"
                + " const e=d.querySelector(\"textarea[ng-model='RadWorkOrder.RescheduleRemark']\");"
                + " return e? setEl(e,v) : '(no Remark field)'; }", remark);
        waitForAngular(400);
        lastRescheduleFill = "Date=" + day + " | Remark=" + rem;
        System.out.println("RadiologyWorkOrder: " + lastRescheduleFill);
        return lastRescheduleFill;
    }

    public boolean rescheduleFilled(String remark) {
        return lastRescheduleFill != null && lastRescheduleFill.startsWith("Date=picked day")
                && lastRescheduleFill.contains("Remark=" + remark);
    }

    /** Click <b>Save</b> ({@code Reshedule()}) in the Reschedule dialog and return the toast. */
    public String clickRescheduleSaveAndGetToast() {
        page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                + " document.querySelectorAll('#toast-container .toast,.toast-message,.toast').forEach(t=>t.remove()); }");
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>(x.getAttribute('ng-click')||'')==='Reshedule();');"
                + " if(b) b.click(); }");
        waitForAngular(3000);
        String toast = "";
        long deadline = System.currentTimeMillis() + 10000;
        while (System.currentTimeMillis() < deadline && toast.isEmpty()) {
            Object now = page.evaluate("() => {" + JS
                    + " const t=[...document.querySelectorAll('.toast-message,.toast')].filter(vis)"
                    + "   .map(x=>norm(x.textContent)).filter(x=>x);"
                    + " return t.length? t[0] : ''; }");
            toast = now == null ? "" : now.toString();
            if (toast.isEmpty()) page.waitForTimeout(400);
        }
        toast = toast.replaceAll("^[^A-Za-z0-9]+", "").replaceAll("^KPJ\\s*Portal\\s*", "").trim();
        lastRescheduleSave = "clicked Save [Reshedule()]";
        System.out.println("RadiologyWorkOrder: " + lastRescheduleSave + " toast=\"" + toast + "\"");
        return toast;
    }
}
