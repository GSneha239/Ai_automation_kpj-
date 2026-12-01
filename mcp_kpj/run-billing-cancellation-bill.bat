@echo off
rem Runs ONLY the Billing - Cancellation - Bill test in com.kpj.tests.Billing_page.Cancellation (READ-ONLY - write calls are aborted in the browser;
rem NO BILL IS CANCELLED: Save is never clicked, the Company Approve Amount window is only opened and closed).
rem   Console log -> test-output\billing-cancellation-bill-run.log
rem   Report      -> test-output\reports\Billing_Cancellation_Bill.html   (the older run-billing-billcancellation.bat writes Billing_BillCancellation.html)
rem   FAIL/BLOCKED/SKIPPED -> test-output\screenshots\CancellationBill\
rem Needs DEVHIS_USER and DEVHIS_PASS (session:  set DEVHIS_USER=yourLogin  /  set DEVHIS_PASS=yourPassword, or once with setx).
rem DEVHIS_URL defaults to devhis (inspected there on 01/12/2026). Other data: set BC_OPTS=-Dbc.mrn=... -Dbc.from=...
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
if "%DEVHIS_USER%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_USER 2^>nul') do set "DEVHIS_USER=%%b"
if "%DEVHIS_PASS%"=="" for /f "skip=2 tokens=2,*" %%a in ('reg query HKCU\Environment /v DEVHIS_PASS 2^>nul') do set "DEVHIS_PASS=%%b"
if "%DEVHIS_USER%"=="" goto :nocreds
if "%DEVHIS_PASS%"=="" goto :nocreds
echo START %DATE% %TIME% DEVHIS_URL=%DEVHIS_URL% > test-output\billing-cancellation-bill-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.Cancellation.CancellationBill" -Ddevhis.postrun=off %BC_OPTS% >> test-output\billing-cancellation-bill-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-cancellation-bill-run.log
echo Report : %CD%\test-output\reports\Billing_Cancellation_Bill.html
echo Log    : %CD%\test-output\billing-cancellation-bill-run.log
rem A non-zero exit means at least one scenario FAILED (see the report for the reason).
exit /b %RC%
:nocreds
echo NOCREDS %DATE% %TIME% - DEVHIS_USER / DEVHIS_PASS not set, nothing was run > test-output\billing-cancellation-bill-run.log
echo DEVHIS_USER and DEVHIS_PASS must be set before running this test. Nothing was run.
exit /b 1
