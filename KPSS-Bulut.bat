@echo off
rem KPSS Takip - verileri bulut veritabanina kopyalar ve uygulamayi buluta gecirir (ya da geri doner).
rem Asil isi scripts\bulut.ps1 yapar.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\bulut.ps1"
