@echo off
rem OPENS AND CLOSES A REAL TEST TILL (RM1) on DevHIS and does not verify it. Needs DEVHIS_USER and DEVHIS_PASS set first.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.Billing_page.CashDeskManagement" "-Ddevhis.postrun=off" "-Dcashdesk.write=true" > test-output\billing-cashdesk-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\billing-cashdesk-run.log
echo Report: %CD%\test-output\reports\Billing_Cash_Desk_Management.html
exit /b %RC%
