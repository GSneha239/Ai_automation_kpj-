@echo off
rem   WRITES one real denomination (a Malaysian banknote label + value, e.g. RM1 = 1) on Billing > Denomination Master.
rem   Logs in automatically with the configured account.
rem   Console log -> test-output\billing-denominationmaster-run.log
rem   Report      -> test-output\reports\Billing_DenominationMaster.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\billing-denominationmaster-run.log
call mvn test "-Dtest=com.kpj.tests.Billing_page.DenominationMaster" -Ddevhis.postrun=off >> test-output\billing-denominationmaster-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\billing-denominationmaster-run.log
echo Report: %CD%\test-output\reports\Billing_DenominationMaster.html
echo Log   : %CD%\test-output\billing-denominationmaster-run.log
exit /b %RC%
