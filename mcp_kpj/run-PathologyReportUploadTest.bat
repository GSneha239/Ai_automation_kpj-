@echo off
rem Needs DEVHIS_USER and DEVHIS_PASS set in the environment. Report: test-output\reports\PathologyReportUploadTest.html
cd /d "%~dp0"
mvn -q test -Dtest=PathologyReportUploadTest
