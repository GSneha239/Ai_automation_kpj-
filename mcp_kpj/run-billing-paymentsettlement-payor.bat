@echo off
rem Runs ONLY the Billing - Payment Settlement - Payor test in com.kpj.tests.Billing_page.PaymentSettlement (READ-ONLY - write calls are aborted
rem in the browser; nothing is settled or saved: Settle Bill, Demand Letter and the payment window are never clicked).
rem   Console log -> test-output\billing-paymentsettlement-payor-run.log
rem   Report      -> test-output\reports\Billing_PaymentSettlement_Payor.html   (same file as the older run-billing-paymentsettlementpayor.bat)
rem   FAIL/BLOCKED/SKIPPED -> test-output\screenshots\PaymentSettlementPayor\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to devhis (test data verified there on 01/12/2026). Other data: set PSS_OPTS=-Dpss.payor=... -Dpss.emptyPayor=...
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\billing-paymentsettlement-payor-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.PaymentSettlement.PayorPaymentSettlement" -Ddevhis.postrun=off %PSS_OPTS% >> test-output\billing-paymentsettlement-payor-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-paymentsettlement-payor-run.log
echo Report : %CD%\test-output\reports\Billing_PaymentSettlement_Payor.html
echo Log    : %CD%\test-output\billing-paymentsettlement-payor-run.log
rem A non-zero exit means at least one scenario FAILED (see the report for the reason).
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\billing-paymentsettlement-payor-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
