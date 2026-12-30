@echo off
rem Needs DEVHIS_USER and DEVHIS_PASS set first. Nothing is saved or paid.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.Billing_page.OnlinePayments" "-Ddevhis.postrun=off" > test-output\billing-onlinepayments-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\billing-onlinepayments-run.log
echo Report: %CD%\test-output\reports\Billing_Online_Payments.html
exit /b %RC%
