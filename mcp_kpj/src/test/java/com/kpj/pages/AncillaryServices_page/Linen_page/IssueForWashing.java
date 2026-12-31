package com.kpj.pages.AncillaryServices_page.Linen_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;
import com.microsoft.playwright.Response;

import java.util.ArrayList;
import java.util.List;

/**
 * Ancillary Services &gt; Linen &gt; <b>Issue For Washing</b> (list {@code #/IssueForWashingList}, form {@code #/addIssueForWashing}).
 *
 * <p>Flow (recorded 2026-12-31, build v2026.12.30.793.1): <b>New</b> &rarr; From Store / To Store (select2) &rarr; Item Code, Item Name, Quantity, Rate,
 * <b>Enter</b> &rarr; the item is added to the list &rarr; Category and Unit Purchase Price in its row &rarr; Remarks &rarr; <b>Save</b> &rarr; toast; the app goes
 * back to the list by itself.</p>
 *
 * <p>App behaviour: Item Code / Item Name suggest real items only when the location has a Linen Group; without one the form warns on opening and takes free text.
 * The Rate typed beside the Quantity is never used (the controller adds every item with rate 0). Choosing the Category asks the server for its rate and overwrites
 * the row's price when it answers, so the price must be typed after that.</p>
 */
public class IssueForWashing extends BasePage {

    private static final String NEW = "[ng-click='AddIssueForWashing();']";
    private static final String SEARCH = "[ng-click='getIssueForWashinglistgridSearch();']";
    private static final String CODE = "input[ng-model='IFWServiceData.ServiceCode']";
    private static final String NAME = "input[ng-model='IFWServiceData.ServiceName']";
    private static final String QTY = "#txtQty";
    private static final String RATE = "input[ng-model='IFWServiceData.rate']";
    private static final String ROW = "#GrdVisitServices tbody tr";
    private static final String CATEGORY = ROW + " select[ng-model='Serv.Category']";
    private static final String ROW_RATE = ROW + " input[ng-model='Serv.rate']";

    public IssueForWashing(Page page) { super(page); }

    // ---- navigation --------------------------------------------------------

    public boolean navigateViaMenu() {
        try { page.waitForFunction("() => window.angular", null, new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }
        if (!Boolean.TRUE.equals(page.evaluate("() => [...document.querySelectorAll('a')].some(x=>/^\\s*ancillary services\\s*$/i.test(x.textContent||'') && x.offsetParent!==null)"))) {
            page.evaluate("() => { const a=document.querySelector('a.sidebar-toggle'); if(a) a.click(); }");
            waitForAngular(1000);
        }
        expandMenuEntry(null, "^\\s*ancillary services\\s*$");
        expandMenuEntry("^\\s*ancillary services\\s*$", "^\\s*linen\\s*$");
        waitForAngular(800);
        try { page.locator("a[href='#/IssueForWashingList']").first().click(new Locator.ClickOptions().setTimeout(8000)); }
        catch (Exception e) { log("menu click", e); }
        return onList();
    }

    public boolean onList() {
        try {
            page.locator(NEW).waitFor(new Locator.WaitForOptions().setTimeout(20000));
            waitForAngular(1500);
            return page.url().contains("IssueForWashingList");
        } catch (Exception e) { log("onList", e); return false; }
    }

    // ---- form --------------------------------------------------------------

    /** Click New; the form is ready when its stores and categories have loaded. */
    public boolean clickNew() {
        watchNewToasts();
        try {
            page.locator(NEW).click(new Locator.ClickOptions().setTimeout(8000));
            page.locator("#SaveButton").waitFor(new Locator.WaitForOptions().setTimeout(15000));
            page.waitForFunction("() => { const f=document.querySelector(\"select[ng-model='IssueForWashing.FromStore']\"), s=angular.element(document.querySelector('#SaveButton')).scope();"
                    + " return f && f.options.length>1 && s && (s.drpCategory||[]).length>0; }", null, new Page.WaitForFunctionOptions().setTimeout(20000));
            waitForAngular(1500);
            return true;
        } catch (Exception e) { log("clickNew", e); return false; }
    }

    /** Pick a store by typing its name in the select2 box; returns the store shown afterwards. */
    public String selectStore(String which, String store) {
        String model = "IssueForWashing." + which;
        try {
            page.evaluate("(m) => { const s=document.querySelector(`select[ng-model='${m}']`); s.parentElement.querySelector('.select2-container').setAttribute('data-qa', m); }", model);
            page.locator("[data-qa='" + model + "'] .select2-choice").click(new Locator.ClickOptions().setTimeout(6000));
            page.locator("#select2-drop input.select2-input").pressSequentially(store, new Locator.PressSequentiallyOptions().setDelay(30));
            waitForAngular(500);
            page.locator("#select2-drop li.select2-result-selectable").getByText(store, new Locator.GetByTextOptions().setExact(true)).first()
                    .click(new Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { log("selectStore " + store, e); page.keyboard().press("Escape"); }
        waitForAngular(500);
        return store(which);
    }

    public String store(String which) {
        return text("(m) => { const o=document.querySelector(`select[ng-model='${m}']`).selectedOptions[0]; const t=o?o.text.trim():''; return /^-+\\s*select/i.test(t)?'':t; }", "IssueForWashing." + which);
    }

    /** Type in Item Code, Item Name, Quantity and Rate. A suggested item whose name holds the typed name is picked; returns what the boxes hold. */
    public List<String> typeItem(String code, String name, String qty, String rate) {
        type(CODE, code);
        type(NAME, name);
        waitForAngular(1500);
        try {
            Locator hit = page.locator(".ac-menu-item:visible").filter(new Locator.FilterOptions().setHasText(name)).first();
            if (hit.count() > 0) { hit.click(new Locator.ClickOptions().setTimeout(3000)); waitForAngular(500); }
        } catch (Exception e) { log("suggestion", e); }
        type(QTY, qty);
        type(RATE, rate);
        return List.of(value(CODE), value(NAME), value(QTY), value(RATE));
    }

    /** Press Enter in the Rate box; returns the rows now in the item list (code | name | category | quantity | price | total). */
    public List<String> pressEnter() {
        page.locator(RATE).press("Enter");
        waitForAngular(1000);
        return rows();
    }

    public List<String> rows() {
        List<String> out = new ArrayList<>();
        Object r = page.evaluate("(s) => [...document.querySelectorAll(s)].map(tr => { const c=[...tr.cells]; const sel=c[3].querySelector('select').selectedOptions[0];"
                + " const v=i=>(c[i].querySelector('input')||{value:c[i].textContent}).value.trim();"
                + " return [v(1),v(2),sel?sel.text.trim():'',v(4),v(5),v(6)].join(' | '); })", ROW);
        if (r instanceof List) for (Object o : (List<?>) r) out.add(String.valueOf(o));
        return out;
    }

    /** Choose the Category of the first row (preferred, else the first offered) and wait for the rate the app looks up; returns the one shown. */
    public String selectCategory(String preferred) {
        try {
            Locator box = page.locator(CATEGORY).first();
            List<String> offered = new ArrayList<>();
            for (String o : box.locator("option").allTextContents()) if (!o.trim().matches("-+\\s*Select\\s*-+")) offered.add(o.trim());
            if (offered.isEmpty()) return "";
            String pick = offered.contains(preferred) ? preferred : offered.get(0);
            page.waitForResponse(r -> r.url().toLowerCase().contains("/api/issueforwashing/fetch"), new Page.WaitForResponseOptions().setTimeout(15000),
                    () -> box.selectOption(new com.microsoft.playwright.options.SelectOption().setLabel(pick)));
        } catch (Exception e) { log("selectCategory", e); }
        waitForAngular(800);
        return text("(s) => { const o=document.querySelector(s).selectedOptions[0]; return o&&o.value?o.text.trim():''; }", CATEGORY);
    }

    /** Type the Unit Purchase Price in the first row and leave the box, which works out the totals. */
    public void enterRowPrice(String price) {
        type(ROW_RATE, price);
        page.locator(ROW_RATE).first().press("Tab");
        waitForAngular(500);
    }

    public String formTotal() { return value("input[ng-model='IssueForWashing.TotalAmount']"); }

    public String enterRemarks(String remarks) {
        type("textarea[ng-model='IssueForWashing.Remarks']", remarks);
        return value("textarea[ng-model='IssueForWashing.Remarks']");
    }

    /** What the server answered to the last Save ("" when nothing was sent). */
    public String lastSaveAnswer = "";

    /** Click Save and return the toast it raises ("" when none). */
    public String saveAndGetToast() {
        watchNewToasts();
        try {
            Response r = page.waitForResponse(x -> x.url().toLowerCase().contains("/api/issueforwashing/iud"), new Page.WaitForResponseOptions().setTimeout(20000),
                    () -> page.locator("#SaveButton").click(new Locator.ClickOptions().setTimeout(6000)));
            lastSaveAnswer = "HTTP " + r.status();
        } catch (Exception e) { log("save", e); }
        try { page.waitForFunction("() => window.__ifwToasts.length>0", null, new Page.WaitForFunctionOptions().setTimeout(10000)); } catch (Exception ignore) { }
        return newToasts();
    }

    // ---- toasts ------------------------------------------------------------

    /** Start collecting toasts; those already on screen are ignored. */
    private void watchNewToasts() {
        page.evaluate("() => { document.querySelectorAll('.toast').forEach(t=>t.setAttribute('data-old','1')); window.__ifwToasts=[];"
                + " if(window.__ifwObs) window.__ifwObs.disconnect();"
                + " window.__ifwObs=new MutationObserver(()=>document.querySelectorAll('.toast:not([data-old])').forEach(t=>{ const m=(t.querySelector('.toast-message')||t).textContent.replace(/\\s+/g,' ').trim();"
                + "   if(m && !window.__ifwToasts.includes(m)) window.__ifwToasts.push(m); })); window.__ifwObs.observe(document.body,{childList:true,subtree:true}); }");
    }

    public String newToasts() { return text("() => (window.__ifwToasts||[]).join(' / ')", null); }

    // ---- list --------------------------------------------------------------

    /** Search the list by both stores; returns the drawn row with this quantity and total and the highest IFW record id ("" when there is none). */
    public String findNewest(String from, String to, String qty, double total) {
        selectStore("FromStore", from);
        selectStore("ToStore", to);
        try {
            page.waitForResponse(r -> r.url().toLowerCase().contains("/api/issueforwashing/fetch"), new Page.WaitForResponseOptions().setTimeout(30000),
                    () -> page.locator(SEARCH).click());
        } catch (Exception e) { log("search", e); }
        waitForAngular(1200);
        return text("([n, q, t]) => { const l=angular.element(document.querySelector(n)).scope().IssueForWashingList||[];"
                + " const hit=l.filter(r=>Number(r.quantity)===Number(q) && Number(r.netamount)===Number(t)).sort((a,b)=>b.id-a.id)[0]; if(!hit) return '';"
                + " const tr=[...document.querySelectorAll('table.nhis-table tbody tr')].find(x=>x.textContent.includes(hit.issueno));"
                + " return tr?[...tr.cells].map(c=>c.textContent.replace(/\\s+/g,' ').trim()).filter(Boolean).join(' | '):''; }", List.of(NEW, qty, String.valueOf(total)));
    }

    // ---- helpers -----------------------------------------------------------

    private void type(String css, String value) {
        try {
            Locator box = page.locator(css).first();
            box.click(new Locator.ClickOptions().setTimeout(5000));
            box.fill("");
            box.pressSequentially(value, new Locator.PressSequentiallyOptions().setDelay(40));
        } catch (Exception e) { log("type " + css, e); }
        waitForAngular(300);
    }

    private String value(String css) { return text("(s) => document.querySelector(s).value", css); }

    private String text(String js, Object arg) {
        try { Object r = page.evaluate(js, arg); return r == null ? "" : r.toString().trim(); }
        catch (Exception e) { log("read", e); return ""; }
    }

    private static void log(String what, Exception e) { System.out.println("IssueForWashing." + what + ": " + String.valueOf(e.getMessage()).split("\n")[0]); }
}
