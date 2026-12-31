@echo off
rem No payment is saved. Needs DEVHIS_USER and DEVHIS_PASS set first.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.Billing_page.SelfPaymentSettlement" "-Ddevhis.postrun=off" > test-output\billing-selfsettlement-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\billing-selfsettlement-run.log
echo Report: %CD%\test-output\reports\Billing_Self_Payment_Settlement.html
exit /b %RC%
