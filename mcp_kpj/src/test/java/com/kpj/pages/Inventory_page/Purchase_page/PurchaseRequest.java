package com.kpj.pages.Inventory_page.Purchase_page;

import com.kpj.pages.BasePage;
import com.microsoft.playwright.Page;

/**
 * Inventory &gt; Purchase &gt; <b>Purchase Request</b> — Page Object.
 *
 * <p>Flow: click <b>New</b> → click <b>Get Items</b> → click <b>Search</b> → tick the checkbox beside the
 * item code → click <b>OK</b> → enter the <b>PR Quantity</b>, <b>Unit Price</b> and <b>Amount</b> → in
 * <b>Purchase Request Details</b> select the <b>PR Type</b>, enter the <b>Delivery Lead Time</b> and
 * select the <b>Delivery Place</b> → click <b>Save</b>.</p>
 *
 * <p>This screen has not been inspected live. It is a sibling of {@link ItemEnquiry} and
 * {@link Quotation} in the same Purchase module, so proven fixes from those screens are applied from the
 * start rather than re-discovered:</p>
 * <ul>
 *   <li>The item picker ("Get Items") is the same shared "Item Search" dialog confirmed on both sibling
 *       screens ({@code ItemSearch.*} models, {@code SearchItem()}), including its blank-search-returns-
 *       nothing behaviour and its checkbox beside the Item Code column.</li>
 *   <li>Checkbox ticks are done as ONE atomic JS call (find, click, sync Angular's
 *       {@code $setViewValue}, all in a single {@code page.evaluate}) — Playwright's own two-round-trip
 *       {@code Locator.check()} was observed on Item Enquiry to report success while the dialog's own
 *       validation still saw nothing selected, because the live app re-renders the row between the
 *       "locate" and "act" round-trips.</li>
 *   <li>Per-item fields (PR Quantity, Unit Price, Amount) are matched against the LAST visible element
 *       for a given model, not the first — Quotation's identical two-item-row screen showed that
 *       {@code querySelector} on a repeated {@code ng-repeat} model name silently grabs an EARLIER row
 *       instead of the one just added.</li>
 * </ul>
 * {@link #describeControls()} dumps every visible control (main form or whichever dialog is open) so
 * anything still fuzzy can be pinned exactly once this has run against the live screen.
 */
public class PurchaseRequest extends BasePage {

    public PurchaseRequest(Page page) { super(page); }

    public String lastBodyText = "", lastMenu = "", lastRoute = "", lastNew = "", lastGetItems = "",
            lastPickerSearch = "", lastPickerRows = "", lastPickerTick = "", lastPickerOk = "",
            lastPrDetails = "", lastPrType = "", lastLeadTime = "", lastDeliveryPlace = "",
            lastSave = "", lastSaveDiagnostics = "";

    /** Shared JS helpers: visibility, text normalising, ng-model tail, top dialog, model-aware setter. */
    private static final String JS =
            "const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
          + "const vis=e=>!!e && !!(e.offsetWidth||e.offsetHeight||e.getClientRects().length);"
          + "const ngOf=e=>e.getAttribute('ng-model')||'';"
          + "const tail=e=>(ngOf(e).split('.').pop()||'');"
          + "const labelOf=e=>{ let l=e.closest('label'); if(l) return norm(l.textContent);"
          + "  if(e.id){ const f=document.querySelector(\"label[for='\"+e.id+\"']\"); if(f) return norm(f.textContent); }"
          + "  const g=e.closest('.form-group,.row,td,div'); return g? norm(g.textContent).slice(0,60):''; };"
          + "const dialogs=()=>[...document.querySelectorAll('.modal,.modal-content,[role=dialog],.sweet-alert')].filter(vis);"
          + "const topDialog=()=>dialogs().pop();"
          + "const pinnedLast=(m)=>{ const all=[...document.querySelectorAll(\"[ng-model='\"+m+\"']\")].filter(vis);"
          + "  return all.length? all[all.length-1] : null; };"
          + "const setEl=(e,v)=>{ if(!e) return '(no-field)'; e.focus(); e.value=v;"
          + "  try{ const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(v); c.$render(); } }catch(err){}"
          + "  e.dispatchEvent(new Event('input',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('change',{bubbles:true}));"
          + "  e.dispatchEvent(new Event('blur',{bubbles:true}));"
          + "  return e.value; };";

    /** Toasts: innermost message first, else a container concatenates every message into one. */
    private static final String TOAST_ELS =
            "const toastEls=()=>{ const all=[...document.querySelectorAll('.toast-message,.toast,[id^=toast]')]"
          + "  .filter(vis); const inner=all.filter(e=>!e.querySelector('.toast-message'));"
          + "  return (inner.length?inner:all); };";

    // ---- navigation ------------------------------------------------------

    /** Application menu &rarr; Inventory &rarr; Purchase &rarr; Purchase Request. */
    public boolean navigateViaMenu(String baseUrl) {
        try { page.waitForFunction("() => window.angular", null,
                new Page.WaitForFunctionOptions().setTimeout(20000)); } catch (Exception ignore) { }

        Object href = null;
        for (int attempt = 1; attempt <= 3; attempt++) {
            clickMenu("^\\s*inventory\\s*$");
            clickMenu("^\\s*purchase\\s*$");
            lastMenu = describeMenu();
            href = page.evaluate("() => {" + JS
                    + " const a=[...document.querySelectorAll('a[href]')]"
                    + "   .find(x=>/^\\s*purchase\\s*request\\s*$/i.test(norm(x.textContent)));"
                    + " if(!a) return ''; a.id='__prMenu'; return a.getAttribute('href')||''; }");
            if (href != null && !href.toString().isEmpty()) break;
            page.waitForTimeout(1500);
        }
        lastRoute = href == null ? "" : href.toString();
        if (!lastRoute.isEmpty()) {
            try { page.locator("#__prMenu").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000)); }
            catch (Exception e) { System.out.println("PurchaseRequest.nav: " + e.getMessage().split("\n")[0]); }
            page.evaluate("() => { const e=document.getElementById('__prMenu'); if(e) e.removeAttribute('id'); }");
            waitForAngular(3500);
        }
        if (!onScreen() && !lastRoute.isEmpty()) {
            String hash = lastRoute.startsWith("#") ? lastRoute : "#" + lastRoute;
            try { page.evaluate("(h) => { { const l = document.createElement('a'); l.href = '#' + String(h).replace(/^#/, ''); document.body.appendChild(l); l.click(); l.remove(); } }", hash.substring(1)); }
            catch (Exception ignore) { }
            waitForAngular(3500);
        }
        Object body = page.evaluate("() => (document.body? document.body.innerText : '')"
                + ".replace(/\\s+/g,' ').trim().slice(0,300)");
        lastBodyText = body == null ? "" : body.toString();
        return onScreen() && !lastBodyText.isEmpty();
    }

    private void clickMenu(String textRegex) {
        page.evaluate("(re) => {" + JS
                + " const rx=new RegExp(re,'i');"
                + " const a=[...document.querySelectorAll('a,li>a,span')].filter(vis)"
                + "   .find(x=>rx.test(norm(x.textContent)));"
                + " if(a) a.click(); }", textRegex);
        waitForAngular(1400);
    }

    public String describeMenu() {
        Object r = page.evaluate("() => {" + JS
                + " return [...new Set([...document.querySelectorAll('a')].filter(vis)"
                + "   .map(a=>norm(a.textContent)+' -> '+(a.getAttribute('href')||''))"
                + "   .filter(t=>t.length>4 && t.length<70))].slice(0,140).join('\\n'); }");
        return r == null ? "" : r.toString();
    }

    /** On this screen — matched on the route the MENU discovered, since the real route is not pinned. */
    public boolean onScreen() {
        String u = page.url().toLowerCase().replace(" ", "").replace("%20", "");
        int h = u.indexOf('#');
        String route = h < 0 ? "" : u.substring(h);
        if (route.contains("patientdashboard") || route.equals("#") || route.isEmpty()) return false;
        if (route.contains("purchaserequest")) return true;
        String menuRoute = lastRoute == null ? "" : lastRoute.toLowerCase().replace("#", "").trim();
        return !menuRoute.isEmpty() && route.contains(menuRoute);
    }

    // ---- diagnostics -------------------------------------------------------

    /** Dump every visible control — the main form, or whichever dialog currently sits on top. */
    public String describeControls() {
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); const root=d||document;"
                + " const out=[];"
                + " for(const e of root.querySelectorAll('select,input,textarea,button,a[ng-click]')){"
                + "   if(!vis(e)) continue;"
                + "   const ng=ngOf(e), click=e.getAttribute('ng-click')||'';"
                + "   if(/setDatepickerDay|prevMonth|nextMonth|showYearsPagination/.test(click)) continue;"
                + "   if(e.tagName==='SELECT') out.push('SELECT \"'+labelOf(e).slice(0,40)+'\" [ng='+ng+'] opts='"
                + "     +e.options.length);"
                + "   else if(e.tagName==='BUTTON'||e.tagName==='A'){"
                + "     const t=norm(e.textContent)||e.value||'';"
                + "     if(t||click) out.push('BTN \"'+t.slice(0,40)+'\" [ng-click='+click+']'); }"
                + "   else out.push(e.tagName+' \"'+(e.placeholder||'').slice(0,30)+'\" [ng='"
                + "     +(ng||'?')+'] type='+(e.type||'')+' label=\"'+labelOf(e).slice(0,45)+'\"'); }"
                + " return (d? '[dialog: '+norm(d.textContent).slice(0,40)+']\\n' : '[main form]\\n')"
                + "   + [...new Set(out)].join('\\n'); }");
        String s = r == null ? "" : r.toString();
        System.out.println("=== PurchaseRequest CONTROLS ===\n" + s);
        return s;
    }

    // ---- New ----------------------------------------------------------------

    public String clickNew() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button,a,input[type=button]')].filter(vis)"
                + "   .find(x=>/^\\s*new\\s*$/i.test(norm(x.textContent)||x.value||'')"
                + "        || /^(fn)?(add|new)/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.id='__prNew'; }");
        try {
            page.locator("#__prNew").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { System.out.println("PurchaseRequest.clickNew: " + e.getMessage().split("\n")[0]); }
        page.evaluate("() => { const e=document.getElementById('__prNew'); if(e) e.removeAttribute('id'); }");
        waitForAngular(1500);
        lastNew = formOpen() ? "New clicked; the form is open" : "New clicked; no form detected";
        System.out.println("PurchaseRequest: " + lastNew);
        return lastNew;
    }

    public boolean formOpen() {
        Object r = page.evaluate("() => {" + JS
                + " return [...document.querySelectorAll('button,a')].filter(vis)"
                + "   .some(x=>/get\\s*items?/i.test(norm(x.textContent))"
                + "        || /OpenItemSearch|getitem/i.test(x.getAttribute('ng-click')||'')); }");
        return Boolean.TRUE.equals(r);
    }

    public boolean newClicked() { return lastNew != null && lastNew.contains("form is open"); }

    // ---- Get Items (same shared "Item Search" picker as Item Enquiry / Quotation) --

    public String clickGetItems() {
        page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/get\\s*items?/i.test(norm(x.textContent))"
                + "        || /OpenItemSearch/i.test(x.getAttribute('ng-click')||''));"
                + " if(b) b.id='__prGetItems'; }");
        try {
            page.locator("#__prGetItems").click(new com.microsoft.playwright.Locator.ClickOptions().setTimeout(6000));
        } catch (Exception e) { System.out.println("PurchaseRequest.clickGetItems: " + e.getMessage().split("\n")[0]); }
        page.evaluate("() => { const e=document.getElementById('__prGetItems'); if(e) e.removeAttribute('id'); }");
        waitForAngular(2000);
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); return d? ('the item picker opened: \"'"
                + "   +norm(d.textContent).slice(0,80)+'\"') : 'no dialog appeared after Get Items'; }");
        lastGetItems = r == null ? "" : r.toString();
        System.out.println("PurchaseRequest: " + lastGetItems);
        return lastGetItems;
    }

    public boolean itemPickerOpen() {
        return lastGetItems != null && lastGetItems.startsWith("the item picker opened");
    }

    /** Click <b>Search</b> inside the item-picker dialog, with the blank-search-returns-nothing fallback. */
    public String lastRemark = "";

    /** Enter the mandatory <b>Remark/Reason *</b> ({@code PurchaseRequest.remarks}, a textarea) and pick the Requester By, if offered. */
    public String enterRemarkAndRequester() {
        lastRemark = "Stock replenishment - automation " + (System.currentTimeMillis() % 100000);
        Object r = page.evaluate("(t) => { const e=[...document.querySelectorAll(\"[ng-model='PurchaseRequest.remarks']\")].find(x=>x.offsetWidth||x.offsetHeight); if(!e) return '(no Remark/Reason box)';"
                + " e.focus(); e.value=t; try{ const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(t); c.$render(); } }catch(err){}"
                + " e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true}));"
                + " const rb=document.querySelector(\"select[ng-model='PurchaseRequest.RequesterBy']\"); let who='';"
                + " if(rb && rb.selectedIndex<=0 && rb.options.length>1){ rb.selectedIndex=1; rb.dispatchEvent(new Event('change',{bubbles:true})); }"
                + " if(rb) who=(rb.options[rb.selectedIndex]||{}).text||'';"
                + " return 'Remark/Reason=' + e.value + (rb ? ' | Requester By=' + who : ''); }", lastRemark);
        waitForAngular(500);
        return String.valueOf(r);
    }

    public String lastItemCode = "";

    /** Put {@code value} in the dialog's Item Code box the way a user types it (model + input/change events). */
    private void setItemCode(String value) {
        page.evaluate("(t) => { const e=document.querySelector(\"[ng-model='ItemSearch.ItemCode']\");"
                + " if(e){ e.focus(); e.value=t;"
                + "   try{ const c=angular.element(e).controller('ngModel'); if(c){ c.$setViewValue(t); c.$render(); } }catch(err){}"
                + "   e.dispatchEvent(new Event('input',{bubbles:true})); e.dispatchEvent(new Event('change',{bubbles:true})); } }", value);
    }

    public String clickSearchAndVerifyRows() {
        // Enter a 2-digit Item Code and Search: item codes are numeric, so a short digit pair lists the items that carry it.
        // Several pairs are tried until one lists data in the table.
        int rows = 0;
        lastItemCode = "";
        for (String code : new String[]{"22", "10", "11", "12", "20", "21", "30", "50", "01", "15", "25"}) {
            setItemCode(code);
            clickSearchInPicker();
            rows = pickerRowCount();
            if (rows > 0) { lastItemCode = code; break; }
        }
        if (rows == 0) { setItemCode(""); clickSearchInPicker(); rows = pickerRowCount(); }
        if (!lastItemCode.isEmpty()) { lastPickerRows = rows + " row(s) after search (Item Code \"" + lastItemCode + "\")"; return lastPickerRows; }
        // Mirrors Item Enquiry's/Quotation's identical picker: a blank search returns nothing on this
        // shared dialog, so broader terms are tried in turn. This screen was observed to return "No
        // items available" for "a" specifically (unlike the sibling screens, where it always found
        // ~5000+ items) — so a couple of alternates are tried before concluding the Material scope on
        // this screen genuinely has nothing to search.
        String[] fallbacks = { "a", "e", "i" };
        for (int i = 0; rows == 0 && i < fallbacks.length; i++) {
            String term = fallbacks[i];
            page.evaluate("(t) => { const e=document.querySelector(\"[ng-model='ItemSearch.ItemName']\");"
                    + " if(e){ e.focus(); e.value=t;"
                    + "   try{ const c=angular.element(e).controller('ngModel');"
                    + "        if(c){ c.$setViewValue(t); c.$render(); } }catch(err){}"
                    + "   e.dispatchEvent(new Event('input',{bubbles:true}));"
                    + "   e.dispatchEvent(new Event('change',{bubbles:true})); } }", term);
            clickSearchInPicker();
            rows = pickerRowCount();
        }
        lastPickerRows = pickerRowCount() + " row(s) after search";
        return lastPickerRows;
    }

    private void clickSearchInPicker() {
        page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return;"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/SearchItem/i.test(x.getAttribute('ng-click')||''))"
                + "   || [...d.querySelectorAll('button,a')].filter(vis)"
                + "     .find(x=>/^\\s*search\\s*$/i.test(norm(x.textContent)));"
                + " if(b) b.click(); }");
        // A validation message (toast) the screen shows instead of searching — read it before it fades.
        String shown = "";
        try {
            page.waitForTimeout(600);
            Object msg = page.evaluate("() => { const norm=s=>(s||'').replace(/\\s+/g,' ').trim();"
                    + " return [...document.querySelectorAll('.toast-message,.toast,.jAlert,.sweet-alert,.alert,[id^=toast]')]"
                    + "   .filter(e=>e.offsetWidth||e.offsetHeight||e.getClientRects().length)"
                    + "   .map(e=>norm(e.textContent).replace(/^\\S?\\s*KPJ Portal\\s*/i,'')).filter(t=>t)"
                    + "   .filter((t,i,a)=>a.indexOf(t)===i).join(' | ').slice(0,200); }");
            shown = msg == null ? "" : msg.toString();
        } catch (Exception ignore) { }
        waitForAngular(3000);
        lastPickerSearch = "clicked Search -> " + pickerRowCount() + " row(s) in the item picker"
                + (shown.isEmpty() ? "" : "; the screen said: '" + shown + "'");
        System.out.println("PurchaseRequest: " + lastPickerSearch);
    }

    /** What {@link #selectStore()} chose, or why it could not. */
    public String lastStore = "";

    /**
     * Select the <b>Store</b> on the request form ({@code PurchaseRequest.StoreID}) — the first real option, waiting up to
     * 20s for the app to fill the list. The item picker's Search ("Please Select Store Name !!!!") depends on it.
     */
    public String selectStore() {
        lastStore = selectStoreIn("select[ng-model='PurchaseRequest.StoreID']", "Administration", "Store", 20000);
        System.out.println("PurchaseRequest: Store = " + lastStore);
        return lastStore;
    }

    public boolean storeSelected() { return lastStore != null && !lastStore.isEmpty() && !lastStore.startsWith("("); }

    /** What {@link #selectPickerStore()} chose, or why it could not. */
    public String lastPickerStore = "";

    /** Select the Store INSIDE the Item Search dialog ({@code ItemSearch.SearchStoreID}); its Search needs one. */
    public String selectPickerStore() {
        String want = lastStore == null ? "" : lastStore.replaceAll("\\s*\\(of \\d+ store\\(s\\)\\)$", "");
        lastPickerStore = selectStoreIn(".modal select[ng-model='ItemSearch.SearchStoreID']", want, "dialog Store", 15000);
        // Choosing the store makes the dialog reload its dependent lists; a Search clicked straight away can return 0 rows.
        page.waitForTimeout(1500);
        System.out.println("PurchaseRequest: dialog Store = " + lastPickerStore);
        return lastPickerStore;
    }

    public boolean pickerStoreSelected() {
        return lastPickerStore != null && !lastPickerStore.isEmpty() && !lastPickerStore.startsWith("(");
    }

    /**
     * Pick a Store in the dropdown matching {@code css}: the one named {@code want} if listed, else a "pharmacy" store
     * (stock-bearing), else the first real option. Selected by index with the dropdown's own change handling and read back,
     * so a selection that does not stick is reported rather than assumed (writing the model by hand put it back on "-Select-").
     */
    private String selectStoreIn(String css, String want, String label, int waitMs) {
        try {
            page.waitForFunction("(s) => { const e=[...document.querySelectorAll(s)].find(x=>x.offsetWidth||x.offsetHeight||x.getClientRects().length);"
                    + " return !!e && [...e.options].some(o=>o.value && !/^-*\\s*select/i.test((o.text||'').trim())); }",
                    css, new Page.WaitForFunctionOptions().setTimeout(waitMs));
        } catch (Exception ignore) { /* reported below from what is really there */ }
        Object r = page.evaluate("([s, want, label]) => {" + JS
                + " const e=[...document.querySelectorAll(s)].find(vis);"
                + " if(!e) return '(no '+label+' dropdown found)';"
                + " const reals=[...e.options].map((o,i)=>({o,i})).filter(x=>x.o.value && !/^-*\\s*select/i.test(norm(x.o.text)));"
                + " if(!reals.length) return '(the '+label+' list is empty: '+e.options.length+' option(s), none selectable)';"
                + " const pick=(want && reals.find(x=>norm(x.o.text)===norm(want)))"
                + "   || reals.find(x=>/^pharmacy/i.test(norm(x.o.text))) || reals[0];"
                + " e.selectedIndex=pick.i;"
                + " e.dispatchEvent(new Event('change',{bubbles:true}));"
                + " try{ angular.element(e).triggerHandler('change'); }catch(x){}"
                + " return 'ok|'+reals.length; }", java.util.Arrays.asList(css, want == null ? "" : want, label));
        waitForAngular(900);
        String res = r == null ? "" : r.toString();
        if (!res.startsWith("ok|")) return res;
        Object shown = page.evaluate("(s) => { const e=[...document.querySelectorAll(s)].find(x=>x.offsetWidth||x.offsetHeight||x.getClientRects().length);"
                + " return e ? ((e.options[e.selectedIndex]||{}).text||'').replace(/\\s+/g,' ').trim() : ''; }", css);
        String text = shown == null ? "" : shown.toString();
        return (text.isEmpty() || text.matches("^-*\\s*[Ss]elect.*"))
                ? "(the " + label + " did not stay selected: shows \"" + text + "\")"
                : text + " (of " + res.substring(3) + " store(s))";
    }

    /** How many SELECTABLE items the picker lists — same filter/row-scoping proven on sibling screens. */
    public int pickerRowCount() {
        Object n = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return 0;"
                + " return [...d.querySelectorAll('input[type=checkbox]')].filter(vis)"
                + "   .filter(e=>!/IsSpecialOrder|isPsychotropicdrug|ChkSelectAll/i.test(ngOf(e)))"
                + "   .filter(e=>e.closest('tr,.ui-grid-row')).length; }");
        return n instanceof Number ? ((Number) n).intValue() : 0;
    }

    public boolean rowsFound() {
        return lastPickerRows != null && !lastPickerRows.startsWith("0 ");
    }

    /**
     * Tick the first real item row's checkbox, beside the Item Code column.
     *
     * <p>Find-and-click in ONE atomic JS call — see the class doc for why.</p>
     */
    public String tickFirstItemInPicker() {
        Object r = page.evaluate("() => {" + JS
                + " const find=() => { const d=topDialog(); if(!d) return '';"
                + "   const cb=[...d.querySelectorAll('input[type=checkbox]')].filter(vis)"
                + "     .filter(e=>!/IsSpecialOrder|isPsychotropicdrug|ChkSelectAll/i.test(ngOf(e)))"
                + "     .filter(e=>e.closest('tr,.ui-grid-row'))[0];"
                + "   if(!cb) return '';"
                + "   if(!cb.id) cb.id='__prItemCb';"
                + "   return cb.id; };"
                + " for (let attempt = 0; attempt < 8; attempt++) {"
                + "   const id=find();"
                + "   if(!id) continue;"
                + "   const cb=document.getElementById(id);"
                + "   if(!cb) continue;"
                + "   const row=cb.closest('tr,.ui-grid-row');"
                + "   const rowText=row? norm(row.textContent).slice(0,90) : '?';"
                + "   if(!cb.checked) cb.click();"
                + "   try{ const c=angular.element(cb).controller('ngModel');"
                + "        if(c){ c.$setViewValue(true); c.$render(); } }catch(err){}"
                + "   cb.dispatchEvent(new Event('change',{bubbles:true}));"
                + "   try{ angular.element(cb).triggerHandler('change'); }catch(err){}"
                + "   if(cb.checked) return 'checked='+cb.checked+'; the row reads: '+rowText; }"
                + " return '(the checkbox would not stay attached across 8 attempts, or the picker has no results)'; }");
        String result = r == null ? "" : r.toString();
        waitForAngular(800);
        lastPickerTick = result.startsWith("checked=")
                ? "ticked the checkbox beside the item code -> " + result
                : "(" + result + ")";
        System.out.println("PurchaseRequest: picker tick -> " + lastPickerTick);
        return lastPickerTick;
    }

    public boolean pickerItemTicked() { return lastPickerTick != null && lastPickerTick.contains("checked=true"); }

    /** Click <b>OK</b> in the item-picker dialog — adds the ticked item to the Purchase Request grid. */
    public String clickOkInPicker() {
        Object r = page.evaluate("() => {" + JS
                + " const d=topDialog(); if(!d) return '(no dialog on screen)';"
                + " const b=[...d.querySelectorAll('button,a')].filter(vis)"
                + "   .find(x=>/^\\s*ok\\s*$/i.test(norm(x.textContent)));"
                + " if(!b) return '(no OK button in the dialog)';"
                + " b.click(); return 'clicked \"'+norm(b.textContent)+'\"'; }");
        lastPickerOk = r == null ? "" : r.toString();
        waitForAngular(1500);

        Object refusal = page.evaluate("() => {" + JS + TOAST_ELS
                + " const t=toastEls().map(x=>norm(x.textContent)).find(x=>x); return t||''; }");
        String refusalText = refusal == null ? "" : refusal.toString();
        if (!refusalText.isEmpty()) {
            lastPickerOk = "clicked, but the dialog refused: \"" + refusalText + "\"";
            System.out.println("PurchaseRequest: picker ok -> " + lastPickerOk);
            return lastPickerOk;
        }

        boolean closed = false;
        long deadline = System.currentTimeMillis() + 8000;
        while (System.currentTimeMillis() < deadline) {
            Object stillOpen = page.evaluate("() => {" + JS
                    + " const d=topDialog(); return !!(d && /item\\s*search/i.test(d.textContent||'')); }");
            if (!Boolean.TRUE.equals(stillOpen)) { closed = true; break; }
            page.waitForTimeout(400);
        }
        lastPickerOk += closed ? "; the item picker closed" : "; the item picker is STILL open after 8s";
        System.out.println("PurchaseRequest: picker ok -> " + lastPickerOk);
        return lastPickerOk;
    }

    public boolean pickerOkClicked() { return lastPickerOk != null && lastPickerOk.startsWith("clicked \""); }

    // ---- PR Quantity / Unit Price / Amount --------------------------------

    /**
     * Enter the <b>PR Quantity</b>, <b>Unit Price</b> and <b>Amount</b> for the item just added — matched
     * against the LAST visible element for each field, not the first, since a repeated
     * {@code ng-repeat} row can silently return an earlier row's control.
     */
    public String enterPrQuantityUnitPriceAmount(String qty, String unitPrice, String amount) {
        Object r = page.evaluate("(a) => {" + JS
                + " const [q, up, amt] = a;"
                + " const boxes=[...document.querySelectorAll('input,textarea')].filter(vis)"
                + "   .filter(e=>e.type!=='hidden' && e.type!=='checkbox' && e.type!=='radio')"
                + "   .filter(e=>!/search|colFilter/i.test(ngOf(e)+' '+(e.placeholder||'')));"
                + " const pickLast=(re)=>{ const m=boxes.filter(x=>re.test(tail(x)+' '+(x.placeholder||'')+' '+labelOf(x)));"
                + "   return m.length? m[m.length-1] : null; };"
                // Pinned from a live run: PR Quantity is Itm.poqty (the same model name Quotation uses
                // for its own Quantity field), Unit Price is Itm.costprize (same field as Quotation's
                // "Cost Price" — this screen just labels the identical concept differently), and Amount
                // is Itm.totalamount. None of the word-anchored guesses (pr.?qty, unit.?price, ^amount$)
                // matched any of these real names.
                + " const qtyEl=pinnedLast('Itm.poqty') || pickLast(/pr.?qty|pr.?quantity|poqty/i);"
                + " const priceEl=pinnedLast('Itm.costprize') || pickLast(/unit.?price|cost.?pri[cz]e/i);"
                + " const amtEl=pinnedLast('Itm.totalamount') || pickLast(/^amount$|total.?amount/i);"
                + " const set=(e,v,name)=>e? setEl(e,v)+' ['+(ngOf(e)||'?')+']' : '(no-'+name+'-field)';"
                + " return JSON.stringify(["
                + "   set(qtyEl,q,'pr-quantity'), set(priceEl,up,'unit-price'), set(amtEl,amt,'amount') ]); }",
                java.util.List.of(qty, unitPrice, amount));
        String json = r == null ? "[]" : r.toString();
        String[] fields = parseJsonArray(json);
        lastPrDetails = "PRQuantity=" + at(fields, 0) + " | UnitPrice=" + at(fields, 1) + " | Amount=" + at(fields, 2);
        waitForAngular(500);
        System.out.println("PurchaseRequest: " + lastPrDetails);
        return lastPrDetails;
    }

    public boolean prQuantityUnitPriceAmountEntered() {
        return lastPrDetails != null && !lastPrDetails.contains("(no-");
    }

    private static String at(String[] a, int i) { return i < a.length ? a[i] : "?"; }

    /** Minimal parser for a flat JSON string array — no library, known shape, no nested quotes/commas. */
    private static String[] parseJsonArray(String json) {
        String body = json.trim();
        if (body.startsWith("[")) body = body.substring(1);
        if (body.endsWith("]")) body = body.substring(0, body.length() - 1);
        if (body.isBlank()) return new String[0];
        java.util.List<String> out = new java.util.ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '"' && (i == 0 || body.charAt(i - 1) != '\\')) { inQuotes = !inQuotes; continue; }
            if (c == ',' && !inQuotes) { out.add(cur.toString()); cur.setLength(0); continue; }
            cur.append(c);
        }
        out.add(cur.toString());
        return out.toArray(new String[0]);
    }

    // ---- Purchase Request Details: PR Type / Delivery Lead Time / Delivery Place --

    /** Select the <b>PR Type</b> — the first real option in whatever select carries "PR Type", or the one named by {@code -Dpr.type=}. */
    public String selectPrType() {
        lastPrType = selectRealOption("pr.?type", "__prType", System.getProperty("pr.type", ""));
        System.out.println("PurchaseRequest: PR type -> " + lastPrType);
        return lastPrType;
    }

    public boolean prTypeSelected() {
        return lastPrType != null && !lastPrType.isEmpty() && !lastPrType.startsWith("(");
    }

    /** Enter the <b>Delivery Lead Time</b>. */
    public String enterDeliveryLeadTime(String value) {
        Object r = page.evaluate("(v) => {" + JS
                + " const boxes=[...document.querySelectorAll('input,textarea')].filter(vis)"
                + "   .filter(e=>e.type!=='hidden' && e.type!=='checkbox' && e.type!=='radio')"
                + "   .filter(e=>!/search|colFilter/i.test(ngOf(e)+' '+(e.placeholder||'')));"
                + " const e=boxes.find(x=>/delivery.?lead.?time|lead.?time/i.test(tail(x)+' '+(x.placeholder||'')+' '+labelOf(x)));"
                + " return e? setEl(e,v)+' ['+(ngOf(e)||'?')+']' : '(no-delivery-lead-time-field)'; }",
                value);
        lastLeadTime = r == null ? "" : r.toString();
        waitForAngular(500);
        System.out.println("PurchaseRequest: " + lastLeadTime);
        return lastLeadTime;
    }

    public boolean deliveryLeadTimeEntered() {
        return lastLeadTime != null && !lastLeadTime.contains("(no-delivery-lead-time-field)");
    }

    /** Select the <b>Delivery Place</b> — the first real option in whatever select carries "delivery place". */
    public String selectDeliveryPlace() {
        lastDeliveryPlace = selectFirstRealOption("delivery.?place", "__prDeliveryPlace");
        System.out.println("PurchaseRequest: delivery place -> " + lastDeliveryPlace);
        return lastDeliveryPlace;
    }

    public boolean deliveryPlaceSelected() {
        return lastDeliveryPlace != null && !lastDeliveryPlace.isEmpty() && !lastDeliveryPlace.startsWith("(");
    }

    private String selectFirstRealOption(String labelRegex, String tempId) { return selectRealOption(labelRegex, tempId, ""); }

    /** As {@link #selectFirstRealOption}, but takes the option whose text is {@code prefer} (case-insensitive) when the list has it. */
    private String selectRealOption(String labelRegex, String tempId, String prefer) {
        Object r = page.evaluate("(a) => {" + JS
                + " const [re, id, prefer] = a;"
                + " document.querySelectorAll('#'+id).forEach(e=>e.removeAttribute('id'));"
                + " const d=topDialog(); const root=d||document;"
                + " const rx=new RegExp(re,'i');"
                + " const e=[...root.querySelectorAll('select')].filter(vis)"
                + "   .find(x=>rx.test(tail(x)+' '+labelOf(x)));"
                + " if(!e) return '(no matching dropdown)';"
                + " e.id=id;"
                + " const reals=[...e.options].map((o,i)=>({o,i}))"
                + "   .filter(x=>x.i>0 && !/^-*\\s*select\\s*-*$/i.test(norm(x.o.text)));"
                + " const pick=(prefer && reals.find(x=>norm(x.o.text).toLowerCase()===prefer.toLowerCase())) || reals[0];"
                + " return reals.length? JSON.stringify({index:pick.i, count:reals.length})"
                + "   : '(the list has no real option)'; }",
                java.util.List.of(labelRegex, tempId, prefer == null ? "" : prefer));
        String info = r == null ? "" : r.toString();
        if (info.startsWith("(")) return info;
        try {
            java.util.Map<String, Object> m = parseFlatJson(info);
            page.locator("#" + tempId).selectOption(
                    new com.microsoft.playwright.options.SelectOption()
                            .setIndex(((Number) m.get("index")).intValue()));
        } catch (Exception e) {
            return "(select failed: " + e.getMessage().split("\n")[0] + ")";
        }
        waitForAngular(700);
        Object t = page.evaluate("(id) => { const e=document.getElementById(id);"
                + " return e? ((e.options[e.selectedIndex]||{}).text||'').trim() : ''; }", tempId);
        page.evaluate("(id) => { const e=document.getElementById(id); if(e) e.removeAttribute('id'); }", tempId);
        return (t == null ? "" : t.toString()) + " [" + info + "]";
    }

    /** Minimal parser for flat {key:number,...} JSON produced above — no library, known shape. */
    private static java.util.Map<String, Object> parseFlatJson(String json) {
        java.util.Map<String, Object> m = new java.util.HashMap<>();
        String body = json.substring(1, json.length() - 1);
        for (String pair : body.split(",")) {
            String[] kv = pair.split(":", 2);
            String key = kv[0].replaceAll("\"", "").trim();
            String val = kv[1].trim();
            if (val.startsWith("\"")) m.put(key, val.replaceAll("\"", ""));
            else m.put(key, Double.parseDouble(val));
        }
        return m;
    }

    // ---- save ---------------------------------------------------------------

    public static boolean isSuccess(String toast) {
        if (toast == null || toast.isBlank()) return false;
        String t = toast.toLowerCase();
        if (t.contains("already") || t.contains("please") || t.contains("error")
                || t.contains("not ")) return false;
        return t.contains("success") || t.contains("saved") || t.contains("added")
                || t.contains("inserted") || t.contains("updated");
    }

    /** What the server answered to the last Save (status, path, start of the body) — names the cause behind a bare "Error!". */
    public String lastSaveHttp = "";

    public String saveAndGetToast() {
        try {
            page.evaluate("() => { try{ if(window.toastr) toastr.clear(); }catch(e){}"
                    + " document.querySelectorAll('#toast-container .toast,.toast-message,.toast,[id^=toast]')"
                    + "   .forEach(t=>t.remove()); }");
        } catch (Exception ignore) { }
        waitForAngular(300);

        final java.util.List<String> saveHttp = new java.util.concurrent.CopyOnWriteArrayList<>();
        final java.util.function.Consumer<com.microsoft.playwright.Response> onSaveResp = r -> {
            try {
                String m = r.request().method();
                if (r.url().toLowerCase().contains("/api/") && r.request().resourceType().matches("xhr|fetch")
                        && ("POST".equals(m) || "PUT".equals(m) || "DELETE".equals(m))
                        && !r.url().contains("getInternalmsgCountOnly")) {
                    String body = r.text();
                    body = body == null ? "" : body.replaceAll("\\s+", " ");
                    saveHttp.add(r.status() + " " + m + " " + r.url().replaceFirst("^https?://[^/]+", "")
                            + " -> " + body.substring(0, Math.min(260, body.length())));
                    String req = r.request().postData();
                    if (req != null) System.out.println("PurchaseRequest: SAVE REQUEST BODY => " + req.replaceAll("\\s+", " "));
                }
            } catch (Exception ignore) { }
        };
        page.onResponse(onSaveResp);
        Object clicked = page.evaluate("() => {" + JS
                + " const b=[...document.querySelectorAll('button,a,input[type=submit],input[type=button]')]"
                + "   .filter(vis).find(x=>/^\\s*save\\s*$/i.test(norm(x.textContent)||x.value||'')"
                + "        || /^(fn)?save/i.test(x.getAttribute('ng-click')||''));"
                + " if(!b) return '(no Save button)';"
                + " b.scrollIntoView({block:'center'}); b.click();"
                + " return 'clicked \"'+(norm(b.textContent)||b.value||'')+'\" [ng-click='"
                + "   +(b.getAttribute('ng-click')||'-')+']'; }");
        String clickedText = clicked == null ? "" : clicked.toString();
        waitForAngular(2500);
        try { acceptSaveDialog(); } catch (Exception ignore) { }

        String toast = "";
        long deadline = System.currentTimeMillis() + 15000;
        while (System.currentTimeMillis() < deadline && toast.isEmpty()) {
            try {
                Object now = page.evaluate("() => {" + JS + TOAST_ELS
                        + " return toastEls().map(x=>norm(x.textContent)); }");
                if (now instanceof java.util.List) {
                    for (Object o : (java.util.List<?>) now) {
                        String s = o.toString();
                        if (!s.isEmpty()) { toast = s; break; }
                    }
                }
            } catch (Exception ignore) { }
            if (toast.isEmpty()) page.waitForTimeout(400);
        }
        page.offResponse(onSaveResp);
        lastSaveHttp = String.join(" | ", saveHttp);
        lastSaveDiagnostics = clickedText + (toast.isEmpty() ? "; no message within 15s" : "");
        lastSave = toast;
        System.out.println("PurchaseRequest: save -> " + lastSaveDiagnostics + " toast=\"" + toast + "\"");
        return toast;
    }
}
