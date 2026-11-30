@echo off
REM ============================================================================
REM  OP - Appointment module  ->  DSH QA - https://dsh-nhisqa.kpjhealth.com.my (user Poovin)
REM
REM  Runs the 5 Appointment flows under com.kpj.tests.Op_Page.Appointment:
REM      TC06_AppointmentList              (Appointment List)
REM      op_appointment_BookAppointment    (Book Appointment)
REM      op_appointment_DoctorwiseAppointmentSchedule (Doctorwise Appointment Schedule)
REM      TC01_MAB                          (Multiple Appointment Booking)
REM      OP_ExistingPatientAppointment     (Existing)
REM
REM  Reports : test-output-appointment-dsh\reports\<Page>.html
REM            test-output-appointment-dsh\SUMMARY_REPORT.html
REM  Exit code: 0 = all steps passed, 1 = one or more steps FAILED.
REM
REM  Just double-click this file. The module list lives in module-runner.bat.
REM ============================================================================
call "%~dp0module-runner.bat" dsh appointment
