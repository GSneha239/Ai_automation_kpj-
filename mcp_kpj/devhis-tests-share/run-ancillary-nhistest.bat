@echo off
REM ============================================================================
REM  Ancillary Services module  ->  NHIS Test - https://nhistest.sancyberhad.com (admin Tieba)
REM
REM  Runs EVERY flow under com.kpj.tests.AncillaryServices_page
REM  Reports : test-output-ancillary-nhistest\reports\<Page>.html
REM            test-output-ancillary-nhistest\SUMMARY_REPORT.html
REM  Exit code: 0 = all steps passed, 1 = one or more steps FAILED.
REM
REM  Just double-click this file. The module list lives in module-runner.bat.
REM ============================================================================
call "%~dp0module-runner.bat" nhistest ancillary
