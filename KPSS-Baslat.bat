@echo off
rem KPSS Takip - cift tikla, uygulama acilsin.
rem Asil isi scripts\baslat.ps1 yapar. -ExecutionPolicy Bypass sadece BU calistirma icin gecerlidir,
rem bilgisayarin genel ayarini degistirmez. %~dp0 = bu .bat dosyasinin bulundugu klasor.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\baslat.ps1"
