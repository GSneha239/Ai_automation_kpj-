@echo off
rem Runs ONLY the Application Configuration Doctor Share test. It SAVES REAL data (one test doctor, put back to 0).
rem Report -> test-output\reports\ApplicationConfiguration_Billing_DoctorShare.html
rem Log    -> test-output\doctorshare-run.log
cd /d "%~dp0"
if not exist test-output mkdir test-output
if "%DEVHIS_URL%"=="" set "DEVHIS_URL=https://devhis.sancyberhad.com"
call mvn test "-Dtest=com.kpj.tests.ApplicationConfiguration_page.Billing_page.DoctorShareMaster" "-Ddevhis.postrun=off" > test-output\doctorshare-run.log 2>&1
set "RC=%ERRORLEVEL%"
echo EXIT=%RC% >> test-output\doctorshare-run.log
echo Report: %CD%\test-output\reports\ApplicationConfiguration_Billing_DoctorShare.html
exit /b %RC%
