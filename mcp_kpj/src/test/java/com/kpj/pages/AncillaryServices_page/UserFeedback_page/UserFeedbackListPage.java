package com.kpj.pages.AncillaryServices_page.UserFeedback_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Ancillary Services &gt; <b>User Feedback List</b> ({@code #/UserFeedbackList}) and its <b>User FeedBack</b> form ({@code #/add-UserFeedback}) - Page Object
 * (recorded 2026-12-10, build v2026.12.10.655; the form's template content was rebuilt as an activity table by v2026.12.16.699 - confirmed live
 * 2026-12-17, see below).
 *
 * <p><b>The list</b>: From / To Date ({@code UserFeedbackList.fromdate/todate}, today), User Name ({@code #UName1}) with a search icon, <b>Search</b>
 * ({@code fnSearchFeedbackList()}), <b>Add</b> ({@code addUserFeedback()}) and the grid {@code #grid1} (User Name, User Name, Template, Date, Status, Edit).</p>
 *
 * <p><b>The form</b>: User Name ({@code #UName1}) with the <b>Search User</b> icon ({@code OpenUserSearchPopupScreen()}), Feedback Template (select2 over
 * {@code #userfeedbackTemp}, {@code UserFeedback.dischargetemplateid}). Picking a template no longer opens a CKEditor - it renders an
 * <b>Activity Name / Score / Max Score</b> table, one row per activity (e.g. "Comments", "Overall Satisfaction" for the only template this
 * environment offers, "Staff Feedback Survey"), each row a plain free-text {@code textarea[ng-model='PS.Description']} (same model name on every
 * row - it is the {@code ng-repeat} loop variable, not a collision). <b>Save</b> ({@code IUDUserFeedbackDetail()}) and <b>Back</b> ({@code closeForm()}).
 * The <b>User Search</b> popup has Location, Name, Last Name, Advance Filters, <b>Search</b> ({@code #example1}, {@code SearchUser()}) and one row per user
 * (Select = {@code SetSearchUser(UR)}, User Name, Name, Last Name).</p>
 *
 * <p>Choosing a user asks the server for that user's saved feedback ({@code GetUserFeedbackTemplatetextDetails}). A user who already has feedback gets the
 * template selected and their saved answers shown at once; a user without feedback keeps the template on -Select-. Save answers with the toast
 * "KPJ Portal User feedback saved successfully." and clears the form.</p>
 */
public class UserFeedbackListPage extends BasePage {

    public static final String LIST_ROUTE = "#/UserFeedbackList";

    public UserFeedbackListPage(Page page) { super(page); }

    public String lastProblem = "", lastToast = "", lastAllToasts = "";
    public boolean toastOnScreen;
    public byte[] toastShot;

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const modal=()=>[...document.querySelectorAll('.modal')].find(m=>m.offsetWidth>0 && getComputedStyle(m).display!=='none' && m.querySelector(\"[ng-click*='SetSearchUser'], #example1\"));"
          + "const userRows=()=>{ const m=modal(); return m?[...m.querySelectorAll('tbody tr')].filter(r=>r.querySelector(\"[ng-click*='SetSearchUser']\")):[]; };"
          + "const ed=()=>{ if(!window.CKEDITOR) return null; const ks=Object.keys(CKEDITOR.instances); const k=ks.find(x=>{ const el=CKEDITOR.instances[x].element; return el && /textdata/i.test(el.$.getAttribute('ng-model')||''); })||ks[0]; return k?CKEDITOR.instances[k]:null; };"
          + "const edVisible=()=>{ const f=document.querySelector('iframe.cke_wysiwyg_frame'); return !!f && vis(f); };";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-ufold]') && !t.querySelector('[data-ufold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";

    // ---- navigation ------------------------------------------------------------------------------------------

    public boolean onList() { String u = page.url().toLowerCase(); return u.contains("userfeedbacklist"); }
    public boolean onForm() { return page.url().toLowerCase().contains("add-userfeedback"); }

    /** Menu button (when the side menu is closed) &gt; Ancillary Services &gt; User Feedback List - as recorded. Falls back to the route. */
    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular && document.querySelectorAll('a').length > 20", null, new Page.WaitForFunctionOptions().setTimeout(30000)); } catch (Exception ignore) { }
        waitForAngular(1000);
        if (Boolean.TRUE.equals(page.evaluate("() => /sidenav-collapsed|sidebar-collapse/.test(document.body.className)"))) {
            try { page.locator("a.sidenav-menu-btn, a.sidebar-toggle").first().click(new Locator.ClickOptions().setTimeout(4000)); } catch (Exception ignore) { }
            waitForAngular(1200);
        }
        for (int attempt = 1; attempt <= 3 && !onList(); attempt++) {
            expandMenuEntry(null, "^\\s*ancillary\\s*services?\\s*$");
            Object tagged = page.evaluate("() => {" + JS + " const a=[...document.querySelectorAll('a[href]')].filter(vis).find(x=>/^#\\/UserFeedbackList$/i.test(x.getAttribute('href')||'') || /^user\\s*feedback\\s*list$/i.test(norm(x.textContent)));"
                    + " if(!a) return false; a.id='__ufMenu'; return true; }");
            if (Boolean.TRUE.equals(tagged)) {
                try { page.locator("#__ufMenu").click(new Locator.ClickOptions().setTimeout(6000)); }
                catch (Exception e) { lastProblem = "menu click failed: " + first(e); }
                page.evaluate("() => { const e=document.getElementById('__ufMenu'); if(e) e.removeAttribute('id'); }");
            }
            try { page.waitForSelector("button[ng-click^='addUserFeedback']", new Page.WaitForSelectorOptions().setTimeout(15000)); } catch (Exception ignore) { }
        }
        if (!onList()) {
            lastProblem = "the menu did not open the list; the route " + LIST_ROUTE + " was used";
            page.evaluate("(h) => { (x => { const a = [...document.querySelectorAll('ul.sidebar-menu a')].find(l => l.getAttribute('href') === x); if (a) a.click(); else { const l = document.createElement('a'); l.href = '#' + String(x).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } })(h); }", LIST_ROUTE);
            try { page.waitForSelector("button[ng-click^='addUserFeedback']", new Page.WaitForSelectorOptions().setTimeout(25000)); } catch (Exception ignore) { }
        }
        waitForAngular(2000);
        return onList();
    }

    // ---- the list ------------------------------------------------------------------------------------------------

    public String fromDate() { return value("input[ng-model='UserFeedbackList.fromdate']"); }
    public String toDate() { return value("input[ng-model='UserFeedbackList.todate']"); }

    public boolean listHasControls() {
        return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector('#UName1') && !!document.querySelector(\"[ng-click^='fnSearchFeedbackList']\") && !!document.querySelector(\"[ng-click^='addUserFeedback']\") && !!document.querySelector('#grid1')"));
    }

    @SuppressWarnings("unchecked")
    public List<String> listColumns() {
        Object r = page.evaluate("() => {" + JS + " const g=document.getElementById('grid1'); return g?[...g.querySelectorAll('.ui-grid-header-cell')].filter(vis).map(h=>norm(h.textContent).replace(/\\s*\\d+$/,'')).filter(Boolean):[]; }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Clicks Search on the list and returns the rows shown (each "cell | cell | ..."). */
    @SuppressWarnings("unchecked")
    public List<String> searchList() {
        try {
            page.waitForResponse(r -> r.url().contains("/api/UserFeedback/Fetch") && String.valueOf(r.request().postData()).contains("GetUserFeedbackGrid"),
                    new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator("button[ng-click^='fnSearchFeedbackList']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)));
        } catch (Exception e) { lastProblem = "the list search did not answer: " + first(e); }
        waitForAngular(2000);
        Object r = page.evaluate("() => {" + JS + " const g=document.getElementById('grid1'); return g?[...g.querySelectorAll('.ui-grid-canvas .ui-grid-row')].map(row=>[...row.querySelectorAll('.ui-grid-cell')].map(c=>norm(c.textContent)).join(' | ')):[]; }");
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Clicks Add and waits for the User FeedBack form. */
    public boolean add() {
        try { page.locator("button[ng-click^='addUserFeedback']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { lastProblem = "Add could not be clicked: " + first(e); return false; }
        try { page.waitForSelector("button[ng-click^='IUDUserFeedbackDetail']", new Page.WaitForSelectorOptions().setTimeout(25000)); }
        catch (Exception e) { lastProblem = "the form did not open"; }
        waitForAngular(2000);
        return onForm();
    }

    /** What the form offers: user name box, search icon, template choices, Save, Back. */
    public Map<String, String> formDetails() {
        Object r = page.evaluate("() => {" + JS + " const t=document.querySelector('#userfeedbackTemp');"
                + " return { userBox: document.querySelector('#UName1')?'yes':'no', searchIcon: document.querySelector(\"[ng-click*='OpenUserSearchPopupScreen']\")?'yes':'no',"
                + "  template: t?norm((t.selectedOptions[0]||{}).textContent):'', templates: t?[...t.options].map(o=>norm(o.textContent)).filter(x=>!/^-+\\s*select/i.test(x)).join(', '):'',"
                + "  save: document.querySelector(\"[ng-click^='IUDUserFeedbackDetail']\")?'yes':'no', back: document.querySelector(\"[ng-click^='closeForm']\")?'yes':'no', userName: (document.querySelector('#UName1')||{}).value||'' }; }");
        return toMap(r);
    }

    // ---- the User Search popup --------------------------------------------------------------------------------------

    /** Clicks the Search User icon, then Search in the popup; returns the number of users listed (-1 when the popup did not open). */
    public int openUserSearchAndSearch() {
        try { page.locator("[ng-click*='OpenUserSearchPopupScreen']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { lastProblem = "the Search User icon could not be clicked: " + first(e); return -1; }
        try { page.waitForFunction("() => {" + JS + " return !!modal(); }", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
        catch (Exception e) { lastProblem = "the User Search popup did not open"; return -1; }
        waitForAngular(800);
        try { page.locator(".modal:visible #example1").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Search in the popup could not be clicked: " + first(e); return 0; }
        try { page.waitForFunction("() => {" + JS + " return userRows().length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(45000)); }
        catch (Exception e) { lastProblem = "no users were listed"; }
        waitForAngular(800);
        return userCount();
    }

    public int userCount() {
        Object n = page.evaluate("() => {" + JS + " return userRows().length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    /** The 0-based row of {@code userName} in the popup, -1 when not listed. */
    public int rowOf(String userName) {
        Object n = page.evaluate("(u) => {" + JS + " return userRows().findIndex(r=>{ const c=r.querySelectorAll('td'); return [...c].some(td=>norm(td.textContent).toUpperCase()===u.toUpperCase()); }); }", userName);
        return n instanceof Number ? ((Number) n).intValue() : -1;
    }

    /** "UserName|Name" of a popup row (0-based). */
    public String rowUser(int index) {
        Object r = page.evaluate("(i) => {" + JS + " const r=userRows()[i]; if(!r) return ''; const sc=window.angular?angular.element(r).scope():null; const u=sc&&sc.UR;"
                + " if(u) return (u.UserName||'')+'|'+norm(((u.FirstName||'')+' '+(u.LastName||'')));"
                + " const c=[...r.querySelectorAll('td')].map(td=>norm(td.textContent)); return (c[1]||'')+'|'+norm((c[2]||'')+' '+(c[3]||'')); }", index);
        return r == null ? "" : r.toString();
    }

    /**
     * Looks for the first user in the popup list WITHOUT saved feedback, starting at row {@code start} (0-based) and going round, checking at most {@code max} users.
     * It asks the server the same question the screen asks when a user is chosen ({@code GetUserFeedbackTemplatetextDetails}) - nothing is changed.
     * Returns {index, user, checked, busy}; index -1 when every user checked already has feedback.
     */
    public Map<String, String> findUserWithoutFeedback(int start, int max) {
        Object r = page.evaluate("async ([start, max]) => {" + JS
                + " const rows=userRows(); const http=angular.element(document.querySelector('#UName1')).injector().get('$http');"
                + " const order=[...rows.keys()].slice(start).concat([...rows.keys()].slice(0,start)); let checked=0; const busy=[];"
                + " for(const i of order){ if(checked>=max) break; const sc=angular.element(rows[i]).scope(); const u=sc&&sc.UR; if(!u||!u.userid) continue; checked++;"
                + "   let d=null; try{ const res=await http.post('/api/UserFeedback/Fetch',{visitadmid:0,id:u.userid,ExecFlag:'GetUserFeedbackTemplatetextDetails'}); d=res.data; }catch(e){ continue; }"
                + "   if(Array.isArray(d) && d.length===0) return {index:String(i), user:u.UserName||'', checked:String(checked), busy:busy.slice(0,8).join(', ')};"
                + "   busy.push(u.UserName); }"
                + " return {index:'-1', user:'', checked:String(checked), busy:busy.slice(0,8).join(', ')}; }", java.util.Arrays.asList(start, max));
        return toMap(r);
    }

    /**
     * Clicks Select on popup row {@code index} (0-based) and waits for the screen's look-up of that user's saved feedback.
     * Returns "has" (the user already has feedback), "none", or "" when the user could not be chosen.
     */
    public String selectUser(int index) {
        Object ok = page.evaluate("(i) => {" + JS + " const r=userRows()[i]; if(!r) return false; const b=r.querySelector(\"[ng-click*='SetSearchUser']\"); b.id='__ufPick'; b.scrollIntoView({block:'center'}); return true; }", index);
        if (!Boolean.TRUE.equals(ok)) { lastProblem = "row " + (index + 1) + " is not in the popup"; return ""; }
        String saved = "";
        try {
            Response res = page.waitForResponse(r -> r.url().contains("/api/UserFeedback/Fetch") && String.valueOf(r.request().postData()).contains("GetUserFeedbackTemplatetextDetails"),
                    new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator("#__ufPick").click(new Locator.ClickOptions().setTimeout(8000)));
            String body = res.text().trim();
            saved = body.equals("[]") || body.isEmpty() ? "none" : "has";
        } catch (Exception e) {
            lastProblem = "choosing the user did not finish: " + first(e);
        }
        page.evaluate("() => { const e=document.getElementById('__ufPick'); if(e) e.removeAttribute('id'); }");
        if ("has".equals(saved)) {
            try { page.waitForFunction("() => {" + JS + " const e=ed(); return !!e && edVisible() && e.getData().length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        }
        waitForAngular(1500);
        return saved;
    }

    public String userName() { return value("#UName1"); }

    /** The "User Details: ..." heading of the form (the chosen user's name). */
    public String userDetails() {
        Object r = page.evaluate("() => {" + JS + " const l=[...document.querySelectorAll('label')].find(x=>/^User Details:/i.test(norm(x.textContent))); return l?norm(l.textContent).replace(/^User Details:\\s*/i,''):''; }");
        return r == null ? "" : r.toString();
    }

    /** The template shown in Feedback Template ("" when -Select-). */
    public String template() {
        Object r = page.evaluate("() => {" + JS + " const t=document.querySelector('#userfeedbackTemp'); if(!t||!t.value) return ''; return norm((t.selectedOptions[0]||{}).textContent); }");
        return r == null ? "" : r.toString();
    }

    /** Picks the template in the select2 (as recorded); {@code preferred} when offered, else the first. Waits for the activity table to render. */
    public String chooseTemplate(String preferred) {
        try {
            page.locator("#s2id_userfeedbackTemp a.select2-choice").click(new Locator.ClickOptions().setTimeout(6000));
            page.waitForSelector(".select2-drop-active .select2-result-label", new Page.WaitForSelectorOptions().setTimeout(6000));
            Locator wanted = page.locator(".select2-drop-active .select2-result-label", new Page.LocatorOptions().setHasText(preferred));
            if (wanted.count() > 0) wanted.first().click();
            else {
                lastProblem = "\"" + preferred + "\" is not offered; the first template was used";
                page.locator(".select2-drop-active .select2-result-label").filter(new Locator.FilterOptions().setHasNotText("Select")).first().click();
            }
        } catch (Exception e) { lastProblem = "the template could not be picked: " + first(e); }
        try { page.waitForFunction("() => {" + JS + " return activityRows().length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
        catch (Exception e) { lastProblem = "the template's activity table did not appear"; }
        waitForAngular(1200);
        return template();
    }

    // ---- the template's activity table (Activity Name / Score / Max Score, one free-text row per activity) ------------------

    private static final String ACTIVITY_JS = JS
            + "const activityRows=()=>[...document.querySelectorAll('table tbody tr')].filter(vis).map(r=>({row:r, label:norm((r.querySelector('td')||{}).textContent||''), ta:r.querySelector(\"textarea[ng-model='PS.Description']\")})).filter(x=>x.label && x.ta);";

    /** Every activity row's label with its current free-text value ("Comments" -&gt; "", "Overall Satisfaction" -&gt; ""). */
    public Map<String, String> questions() {
        Object r = page.evaluate("() => {" + ACTIVITY_JS + " const out={}; activityRows().forEach(x=>out[x.label]=x.ta.value||''); return out; }");
        return toMap(r);
    }

    /** All activity rows' current text, concatenated (what Save sends, reread after a Search brings a saved record back). */
    public String editorText() {
        Object r = page.evaluate("() => {" + ACTIVITY_JS + " return activityRows().map(x=>x.label+': '+(x.ta.value||'')).join(' | '); }");
        return r == null ? "" : r.toString();
    }

    /** Same as {@link #editorText()} - the old CKEditor's HTML and the activity table's text are the same single property to check here. */
    public String editorHtml() { return editorText(); }

    /**
     * Sets one activity row's free-text value (overwrites whatever was there, as a person would clear and retype it).
     * Returns the new value ("" when the row is not in the table).
     */
    public String answer(String rowLabel, String answer) {
        Object r = page.evaluate("([label, val]) => {" + ACTIVITY_JS
                + " const x=activityRows().find(x=>x.label.toLowerCase().includes(label.toLowerCase())); if(!x) return null;"
                + " const setter=Object.getOwnPropertyDescriptor(window.HTMLTextAreaElement.prototype,'value').set; setter.call(x.ta, val);"
                + " x.ta.dispatchEvent(new Event('input',{bubbles:true})); x.ta.dispatchEvent(new Event('change',{bubbles:true})); return x.ta.value; }",
                java.util.Arrays.asList(rowLabel, answer));
        if (r == null) { lastProblem = "the activity row \"" + rowLabel + "\" is not in the template"; return ""; }
        waitForAngular(300);
        return r.toString();
    }

    // ---- Save and its message ---------------------------------------------------------------------------------------------

    private void watchMessages() {
        page.evaluate("() => { window.__ufToasts=[]; if(window.__ufObs) window.__ufObs.disconnect();"
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-ufold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-ufold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__ufToasts.includes(t)) window.__ufToasts.push(t); }); };"
                + " window.__ufObs=new MutationObserver(grab); window.__ufObs.observe(document.body,{childList:true,subtree:true}); }");
        toastShot = null;
        toastOnScreen = false;
        lastToast = "";
        lastAllToasts = "";
    }

    private static String clean(String toast) {
        return toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    /** Clicks Save and returns the message the screen answers with; {@link #toastShot} is taken while it is on screen. */
    public String save() {
        watchMessages();
        try { page.locator("button[ng-click^='IUDUserFeedbackDetail']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { lastProblem = "Save could not be clicked: " + first(e); return ""; }
        int hidden = 0;
        for (int i = 0; i < 150; i++) {
            if (Boolean.TRUE.equals(page.evaluate("() => (window.__ufToasts||[]).length > 0"))) {
                boolean painted = Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                if (painted || ++hidden > 40) {
                    try { toastShot = page.screenshot(); } catch (Exception ignore) { }
                    toastOnScreen = painted && Boolean.TRUE.equals(page.evaluate(TOAST_SHOWING));
                    break;
                }
            }
            page.waitForTimeout(100);
        }
        Object all = page.evaluate("() => (window.__ufToasts||[]).join(' || ')");
        lastAllToasts = all == null ? "" : clean(all.toString());
        Object one = page.evaluate("() => { const a=window.__ufToasts||[]; return a.find(x=>/succe/i.test(x)) || a[0] || ''; }");
        lastToast = one == null ? "" : clean(one.toString());
        waitForAngular(2500);
        return lastToast;
    }

    /** Clicks Back and waits for the list. */
    public boolean back() {
        try { page.locator("button[ng-click^='closeForm']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Back could not be clicked: " + first(e); }
        try { page.waitForSelector("button[ng-click^='addUserFeedback']", new Page.WaitForSelectorOptions().setTimeout(20000)); } catch (Exception ignore) { }
        waitForAngular(1500);
        return onList();
    }

    // ---- helpers ------------------------------------------------------------------------------------------------------------

    private String value(String css) {
        Object v = page.evaluate("(c) => { const e=document.querySelector(c); return e?e.value:''; }", css);
        return v == null ? "" : v.toString();
    }

    private static Map<String, String> toMap(Object r) {
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) for (Object k : ((Map<?, ?>) r).keySet()) out.put(String.valueOf(k), String.valueOf(((Map<?, ?>) r).get(k)));
        return out;
    }

    private static String first(Exception e) {
        String m = String.valueOf(e.getMessage());
        int i = m.indexOf('\n');
        return (i > 0 ? m.substring(0, i) : m).trim();
    }
}
