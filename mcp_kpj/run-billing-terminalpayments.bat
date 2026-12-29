@echo off
rem Billing - Terminal Payments. Searches and exports only; no payment is made or changed.
rem Report -> test-output\reports\Billing_Terminal_Payments.html
rem Log    -> test-output\billing-terminalpayments-run.log
rem Needs DEVHIS_USER and DEVHIS_PASS set first.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.Billing_page.TerminalPayments" "-Ddevhis.postrun=off" > test-output\billing-terminalpayments-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\billing-terminalpayments-run.log
echo Report: %CD%\test-output\reports\Billing_Terminal_Payments.html
exit /b %RC%
