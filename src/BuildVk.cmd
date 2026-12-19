@echo off
setlocal
if "%~1"=="" exit /b 2
if "%~2"=="" exit /b 2
if not defined VCToolsInstallDir call "%ProgramFiles(x86)%\Microsoft Visual Studio\18\BuildTools\VC\Auxiliary\Build\vcvars64.bat" >nul
if errorlevel 1 exit /b 1
pushd "%~2" || exit /b 1
cl.exe /nologo /std:c++17 /O2 /MT /EHsc /LD /I"%~1" "%~dp0IsoVk.cpp" /Fe:PZIsoVk.dll
if errorlevel 1 exit /b 1
cl.exe /nologo /std:c++17 /O2 /MT /EHsc /I"%~1" "%~dp0VkCheck.cpp" /Fe:VkCheck.exe
if errorlevel 1 exit /b 1
VkCheck.exe
if errorlevel 1 exit /b 1
popd