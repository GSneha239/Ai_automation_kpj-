@echo off
rem Runs ONLY the Compounding/Repacking Approval test. It SAVES REAL records and uses stock.
rem Report -> test-output\reports\Inventory_Others_CompoundingRepackingApproval.html
rem Log    -> test-output\compoundingrepackingapproval-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.Inventory_page.Others_page.CompoundingRepackingApproval" "-Ddevhis.postrun=off" > test-output\compoundingrepackingapproval-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\compoundingrepackingapproval-run.log
echo Report: %CD%\test-output\reports\Inventory_Others_CompoundingRepackingApproval.html
exit /b %RC%
