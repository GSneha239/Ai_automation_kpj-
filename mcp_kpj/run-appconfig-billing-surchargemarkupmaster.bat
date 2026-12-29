@echo off
rem   WRITES one real surcharge markup on Application Configuration > Billing > Surcharge Markup Master.
rem   Logs in automatically with the configured account.
rem   Console log -> test-output\appconfig-billing-surchargemarkupmaster-run.log
rem   Report      -> test-output\reports\ApplicationConfig_Billing_SurchargeMarkupMaster.html
cd /d "%~dp0"
if not exist test-output mkdir test-output
echo START %DATE% %TIME% > test-output\appconfig-billing-surchargemarkupmaster-run.log
call mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Billing_page.SurchargeMarkupMaster" -Ddevhis.postrun=off >> test-output\appconfig-billing-surchargemarkupmaster-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% END %DATE% %TIME% >> test-output\appconfig-billing-surchargemarkupmaster-run.log
echo Report: %CD%\test-output\reports\ApplicationConfig_Billing_SurchargeMarkupMaster.html
echo Log   : %CD%\test-output\appconfig-billing-surchargemarkupmaster-run.log
exit /b %RC%
