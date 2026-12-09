package com.kpj.pages.InternalMessaging_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.options.SelectOption;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * <b>Internal Messaging</b> ({@code #/InternalMessaging}) - Page Object (recorded 2026-12-09, build v2026.12.09.644).
 *
 * <p>The screen is opened with the <b>bell icon</b> in the top bar (a link to {@code #/InternalMessaging} with the unread count). It has a From / To Date and MRN filter with
 * <b>Search</b> ({@code SearchAllmsg()}) and two lists: <b>Inbox</b> ({@code #grid1}: Select, Location, From, Date, Message, Patient Name, Read, View, Forward, File, Replied) and
 * <b>Sent</b> ({@code #grid2}: Select, Location, To, Date, Message, Patient Name, Read, View, File). The <b>+</b> button ({@code openchatwindow()}) opens the <b>CHAT WINDOW</b>
 * ({@code .modal.chat}): Location* (preselected), Department ({@code InternalMessaging.department}, {@code SearchDoctorByDepartment()}), a list of people with a tick box each
 * ({@code Doctor.selectdoctor}, {@code setemail()}), MRN, the message box ({@code InternalMessaging.Message}), the send arrow ({@code sendmsg()}), E-mail, camera, file and Close
 * ({@code closechatwindow()}). A second modal ({@code #Forwardwindow}) has a department select of its own, so everything here is scoped to {@code .modal.chat}.</p>
 *
 * <p>Sending answers with the toast "KPJ Portal Message sent Successfully.".</p>
 */
public class InternalMessaging extends BasePage {

    public InternalMessaging(Page page) { super(page); }

    public String lastProblem = "", lastToast = "", lastAllToasts = "";
    /** The unread count on the bell icon when it was clicked ("" when none was shown). */
    public String bellBefore = "";
    public boolean toastOnScreen;
    public byte[] toastShot;

    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const TICK=\"[ng-model='Doctor.selectdoctor']\";"
          + "const chat=()=>[...document.querySelectorAll('.modal.chat')].find(m=>m.offsetWidth>0 && getComputedStyle(m).display!=='none');"
          + "const personRows=()=>{ const m=chat(); return m?[...m.querySelectorAll('tr')].filter(r=>r.querySelector(TICK)):[]; };"
          + "const personName=r=>norm([...r.children].filter(c=>!c.querySelector('input')).map(c=>c.textContent).join(' '));"
          + "const grid=id=>document.getElementById(id);"
          + "const gridHead=g=>g?[...g.querySelectorAll('.ui-grid-header-cell')].filter(vis).map(h=>norm(h.textContent).replace(/\\s*\\d+$/,'')):[];";

    private static final String TOAST_SHOWING = "() => [...document.querySelectorAll('.toast, #toast-container > *')].some(t => !t.closest('[data-imold]') && !t.querySelector('[data-imold]') && t.offsetWidth > 0 && parseFloat(getComputedStyle(t).opacity) >= 0.3)";

    // ---- the screen -------------------------------------------------------------------------------------------

    public boolean onScreen() { return page.url().toLowerCase().contains("internalmessaging"); }

    /** The unread count shown on the bell icon, "" when there is none. */
    public String bellCount() {
        Object t = page.evaluate("() => { const e=document.getElementById('msgcount'); return e?(e.textContent||'').trim():''; }");
        return t == null ? "" : t.toString();
    }

    /** Clicks the bell icon in the top bar (as recorded) and waits for the screen. */
    public boolean openViaBell() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(15000)); } catch (Exception ignore) { }
        waitForAngular(1500);
        // the unread count fills in a moment after the dashboard has loaded
        try { page.waitForFunction("() => { const e=document.getElementById('msgcount'); return !!e && /[0-9]/.test(e.textContent||''); }", null, new Page.WaitForFunctionOptions().setTimeout(8000)); } catch (Exception ignore) { }
        bellBefore = bellCount();
        try {
            page.locator("a[href='#/InternalMessaging']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) {
            lastProblem = "the bell icon could not be clicked: " + first(e);
            page.evaluate("() => { window.location.hash = '#/InternalMessaging'; }");
        }
        try { page.waitForSelector("[ng-click^='openchatwindow']", new Page.WaitForSelectorOptions().setTimeout(40000)); }
        catch (Exception e) { lastProblem = "the screen did not finish loading"; }
        waitForAngular(2500);
        return onScreen();
    }

    public String fromDate() { return dateValue("InternalMessaging.FromDate"); }
    public String toDate() { return dateValue("InternalMessaging.ToDate"); }

    private String dateValue(String model) {
        Object v = page.evaluate("(m) => { const e=document.querySelector(`[ng-model='${m}']`); return e?e.value:''; }", model);
        return v == null ? "" : v.toString();
    }

    /** True when the screen has the MRN filter and the Search button. */
    public boolean hasFilters() {
        return Boolean.TRUE.equals(page.evaluate("() => !!document.querySelector(\"[ng-model='InternalMessaging.FMRNO']\") && !!document.querySelector(\"[ng-click^='SearchAllmsg']\")"));
    }

    /** Clicks Search and waits for the lists. */
    public void search() {
        try { page.locator("button[ng-click^='SearchAllmsg']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Search could not be clicked: " + first(e); return; }
        waitForAngular(3000);
    }

    // ---- the Inbox and Sent lists -------------------------------------------------------------------------------

    @SuppressWarnings("unchecked")
    private List<String> texts(String js, Object arg) {
        Object r = page.evaluate(js, arg);
        List<String> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) out.add(String.valueOf(o));
        return out;
    }

    public List<String> inboxColumns() { return texts("(id) => {" + JS + " return gridHead(grid(id)); }", "grid1"); }
    public List<String> sentColumns() { return texts("(id) => {" + JS + " return gridHead(grid(id)); }", "grid2"); }

    /** The "of N items" total of a list ({@code grid1} = Inbox, {@code grid2} = Sent); -1 when it is not shown. */
    public int total(String gridId) {
        Object t = page.evaluate("(id) => { const g=document.getElementById(id); const e=g&&g.querySelector('.ui-grid-pager-count'); const m=((e&&e.textContent)||'').match(/of\\s+([0-9]+)\\s+items/i); return m?parseInt(m[1],10):-1; }", gridId);
        return t instanceof Number ? ((Number) t).intValue() : -1;
    }

    /** The rows of the Sent list as {Location, To, Date, Message, ...} (newest first, as the screen lists them). */
    @SuppressWarnings("unchecked")
    public List<Map<String, String>> sentRows() {
        Object r = page.evaluate("() => {" + JS + " const g=grid('grid2'); if(!g) return []; const head=gridHead(g);"
                + " return [...g.querySelectorAll('.ui-grid-row')].map(row=>{ const o={}; [...row.querySelectorAll('.ui-grid-cell')].forEach((c,i)=>{ if(head[i]) o[head[i]]=norm(c.textContent); }); return o; }); }");
        List<Map<String, String>> out = new ArrayList<>();
        if (r instanceof List) for (Object o : (List<Object>) r) {
            Map<String, String> m = new LinkedHashMap<>();
            for (Map.Entry<String, Object> e : ((Map<String, Object>) o).entrySet()) m.put(e.getKey(), String.valueOf(e.getValue()));
            out.add(m);
        }
        return out;
    }

    // ---- the chat window ---------------------------------------------------------------------------------------------

    public boolean chatOpen() {
        return Boolean.TRUE.equals(page.evaluate("() => {" + JS + " return !!chat(); }"));
    }

    /** Clicks the + button and waits for the CHAT WINDOW. */
    public boolean openChat() {
        try { page.locator("[ng-click^='openchatwindow']:visible").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { lastProblem = "the + button could not be clicked: " + first(e); return false; }
        try { page.waitForFunction("() => {" + JS + " return !!chat(); }", null, new Page.WaitForFunctionOptions().setTimeout(15000)); }
        catch (Exception e) { lastProblem = "the chat window did not open"; }
        waitForAngular(2000);
        return chatOpen();
    }

    /** What the chat window offers: Location selected, number of departments, and which controls are present. */
    public Map<String, String> chatDetails() {
        Object r = page.evaluate("() => {" + JS + " const m=chat(); if(!m) return {};"
                + " const loc=m.querySelector('select#MessageLocation'); const dep=m.querySelector(\"select[ng-model='InternalMessaging.department']\");"
                + " return { location: loc?norm((loc.selectedOptions[0]||{}).textContent):'', departments: dep?String(dep.options.length-1):'0', department: dep?norm((dep.selectedOptions[0]||{}).textContent):'',"
                + "  search: m.querySelector(\"[ng-model='Search.doctorname']\")?'yes':'no', mrn: m.querySelector(\"[ng-model='InternalMessaging.MRNO']\")?'yes':'no', box: m.querySelector(\"[ng-model='InternalMessaging.Message']\")?'yes':'no',"
                + "  send: m.querySelector(\"[ng-click*='sendmsg']\")?'yes':'no', email: m.querySelector(\"[ng-model='VideoChat.EmailID']\")?'yes':'no', file: m.querySelector(\"[ng-model='InternalMessaging.AttachFileData']\")?'yes':'no',"
                + "  close: m.querySelector(\"button[ng-click^='closechatwindow']\")?'yes':'no', allowed: /allowed:/i.test(m.textContent)?'yes':'no' }; }");
        Map<String, String> out = new LinkedHashMap<>();
        if (r instanceof Map) for (Object k : ((Map<?, ?>) r).keySet()) out.put(String.valueOf(k), String.valueOf(((Map<?, ?>) r).get(k)));
        return out;
    }

    /** Selects the department (as recorded) and waits for its people. Returns the department now shown. */
    public String pickDepartment(String wanted) {
        Locator sel = page.locator(".modal.chat select[ng-model='InternalMessaging.department']");
        try {
            sel.selectOption(new SelectOption().setLabel(wanted));
        } catch (Exception e) {
            lastProblem = "\"" + wanted + "\" is not offered as a department: " + first(e);
            try { sel.selectOption(new SelectOption().setIndex(1)); } catch (Exception ignore) { }
        }
        try { page.waitForFunction("() => {" + JS + " return personRows().length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(20000)); }
        catch (Exception e) { lastProblem = "no people were listed for the department"; }
        waitForAngular(1200);
        Object d = page.evaluate("() => {" + JS + " const m=chat(); const s=m&&m.querySelector(\"select[ng-model='InternalMessaging.department']\"); return s?norm((s.selectedOptions[0]||{}).textContent):''; }");
        return d == null ? "" : d.toString();
    }

    /** The names listed for the chosen department, in the order shown. */
    public List<String> people() {
        return texts("() => {" + JS + " return personRows().map(personName); }", null);
    }

    /** The names that are ticked now. */
    public List<String> tickedPeople() {
        return texts("() => {" + JS + " return personRows().filter(r=>r.querySelector(TICK).checked).map(personName); }", null);
    }

    /**
     * Ticks one person with a real click: {@code preferred} when listed, else the same place as recorded (row {@code fallbackRow}, 1-based), else the first. Returns "row|name" or "" when nothing could be ticked.
     */
    public String tickPerson(String preferred, int fallbackRow) {
        List<String> names = people();
        if (names.isEmpty()) { lastProblem = "nobody is listed"; return ""; }
        int idx = -1;
        for (int i = 0; i < names.size() && idx < 0; i++) if (names.get(i).equalsIgnoreCase(preferred)) idx = i;
        if (idx < 0) idx = Math.min(Math.max(fallbackRow, 1), names.size()) - 1;
        Object ok = page.evaluate("(i) => {" + JS + " const r=personRows()[i]; if(!r) return false; const c=r.querySelector(TICK); c.id='__imTick'; c.scrollIntoView({block:'center'}); return true; }", idx);
        if (!Boolean.TRUE.equals(ok)) { lastProblem = "the person's row is gone"; return ""; }
        try { page.locator("#__imTick").click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "the tick box could not be clicked: " + first(e); }
        page.evaluate("() => { const e=document.getElementById('__imTick'); if(e) e.id='ChkParameterList'; }");
        waitForAngular(900);
        return (idx + 1) + "|" + names.get(idx);
    }

    /** Types the message and returns what the box then holds. */
    public String typeMessage(String text) {
        Locator box = page.locator(".modal.chat textarea[ng-model='InternalMessaging.Message']");
        try {
            box.click(new Locator.ClickOptions().setTimeout(6000));
            box.fill(text);
            waitForAngular(600);
        } catch (Exception e) { lastProblem = "the message could not be typed: " + first(e); }
        return message();
    }

    public String message() {
        Object v = page.evaluate("() => { const e=document.querySelector(\".modal.chat textarea[ng-model='InternalMessaging.Message']\"); return e?e.value:''; }");
        return v == null ? "" : v.toString();
    }

    // ---- Send and its message -----------------------------------------------------------------------------------------

    /** Starts collecting the messages that appear from now on. Messages already on screen are only marked (clearing them upsets the app's toast component). */
    private void watchMessages() {
        page.evaluate("() => { window.__imToasts=[]; if(window.__imObs) window.__imObs.disconnect();"
                + " document.querySelectorAll('.toast, .toast-message').forEach(t=>t.setAttribute('data-imold','1'));"
                + " const grab=()=>{ document.querySelectorAll('.toast-message,.toast').forEach(el=>{ if(el.closest('[data-imold]')) return; const t=(el.textContent||'').replace(/\\s+/g,' ').trim(); if(t && !window.__imToasts.includes(t)) window.__imToasts.push(t); }); };"
                + " window.__imObs=new MutationObserver(grab); window.__imObs.observe(document.body,{childList:true,subtree:true}); }");
        toastShot = null;
        toastOnScreen = false;
        lastToast = "";
        lastAllToasts = "";
    }

    private static String clean(String toast) {
        return toast.replace("×", "").replaceAll("KPJ\\s*Portal", "").replaceAll("\\s+", " ").trim();
    }

    private void readMessages() {
        Object all = page.evaluate("() => (window.__imToasts||[]).join(' || ')");
        lastAllToasts = all == null ? "" : clean(all.toString());
        Object one = page.evaluate("() => { const a=window.__imToasts||[]; return a.find(x=>/succe|sent/i.test(x)) || a[0] || ''; }");
        lastToast = one == null ? "" : clean(one.toString());
    }

    /** Clicks the send arrow and returns the message the screen answers with; {@link #toastShot} is taken while it is on screen. */
    public String send() {
        watchMessages();
        try {
            page.locator(".modal.chat a[ng-click*='sendmsg']:visible").first().click(new Locator.ClickOptions().setTimeout(8000));
        } catch (Exception e) { lastProblem = "Send could not be clicked: " + first(e); return ""; }
        int hidden = 0;
        for (int i = 0; i < 150; i++) {
            if (Boolean.TRUE.equals(page.evaluate("() => (window.__imToasts||[]).length > 0"))) {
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
        waitForAngular(2500);   // let the window and the lists settle after the send
        return lastToast;
    }

    /**
     * The conversation part of the chat window after a send shows the message as a bubble headed "Employee 1207 -&gt; Employee 1300" with the time. Returns that bubble's heading and text,
     * "" when {@code snippet} is not shown in the window outside the message box.
     */
    public String sentBubble(String snippet) {
        Object r = page.evaluate("(s) => {" + JS + " const m=chat(); if(!m) return ''; const hit=[...m.querySelectorAll('div,p,span')].filter(e=>vis(e) && !e.closest('textarea') && e.children.length<=3 && norm(e.textContent).includes(s));"
                + " if(!hit.length) return ''; const inner=hit.sort((a,b)=>norm(a.textContent).length-norm(b.textContent).length)[0]; let b=inner; for(let i=0;i<4&&b.parentElement&&b.parentElement!==m;i++){ if(/→|->/.test(norm(b.textContent))) break; b=b.parentElement; } return norm(b.textContent); }", snippet);
        return r == null ? "" : r.toString();
    }

    /** Clicks Close in the chat window and returns whether the window is gone. */
    public boolean closeChat() {
        try { page.locator(".modal.chat button.btn-danger[ng-click^='closechatwindow']:visible").first().click(new Locator.ClickOptions().setTimeout(6000)); }
        catch (Exception e) { lastProblem = "Close could not be clicked: " + first(e); }
        waitForAngular(1800);
        return !chatOpen();
    }

    private static String first(Exception e) {
        String m = String.valueOf(e.getMessage());
        int i = m.indexOf('\n');
        return (i > 0 ? m.substring(0, i) : m).trim();
    }
}
