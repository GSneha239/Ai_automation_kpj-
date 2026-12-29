@echo off
rem Runs ONLY the Linen Item Master tests. Nothing is saved in the application.
rem Report -> test-output\reports\AncillaryServices_Linen_LinenItemMaster.html
rem Log    -> test-output\linenitemmaster-run.log
rem Needs DEVHIS_USER and DEVHIS_PASS set first.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.Linen_page.LinenItemMaster" "-Ddevhis.postrun=off" > test-output\linenitemmaster-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\linenitemmaster-run.log
echo Report: %CD%\test-output\reports\AncillaryServices_Linen_LinenItemMaster.html
exit /b %RC%
