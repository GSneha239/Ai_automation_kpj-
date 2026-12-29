@echo off
rem MRD - SMRP Submission. Nothing is submitted, resent or saved.
rem Report -> test-output\reports\MRD_SMRP_Submission.html
rem Log    -> test-output\mrd-smrpsubmission-run.log
rem Needs DEVHIS_USER and DEVHIS_PASS set first.
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.AncillaryServices_page.MRD_page.SmrpSubmission" "-Ddevhis.postrun=off" > test-output\mrd-smrpsubmission-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\mrd-smrpsubmission-run.log
echo Report: %CD%\test-output\reports\MRD_SMRP_Submission.html
exit /b %RC%
