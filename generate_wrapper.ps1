# Generate Gradle Wrapper for PyChromeDroid
# Run this in PowerShell

$projectDir = "C:\Users\aditya.singh.exe\.gemini\antigravity\brain\ba0ba346-e618-4454-b93d-e43257c771b2\scratch\PyChromeDroid"
$gradleVersion = "8.5"
$distUrl = "https://services.gradle.org/distributions/gradle-${gradleVersion}-bin.zip"

Write-Host "Generating Gradle wrapper (version $gradleVersion)..."

# Create wrapper directory
$wrapperDir = Join-Path $projectDir "gradle\wrapper"
if (-not (Test-Path $wrapperDir)) {
    New-Item -ItemType Directory -Path $wrapperDir -Force | Out-Null
}

# Create gradle-wrapper.properties
$propsPath = Join-Path $wrapperDir "gradle-wrapper.properties"
@"
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=$distUrl
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
"@ | Set-Content -Path $propsPath -Encoding UTF8

# Download gradle-wrapper.jar
$jarUrl = "https://github.com/gradle/gradle/raw/v${gradleVersion}/gradle/wrapper/core/src/main/resources/org/gradle/wrapper/gradle-wrapper.jar"
$jarPath = Join-Path $wrapperDir "gradle-wrapper.jar"
Write-Host "Downloading gradle-wrapper.jar..."
try {
    Invoke-WebRequest -Uri $jarUrl -OutFile $jarPath -UseBasicParsing
    Write-Host "Downloaded gradle-wrapper.jar"
} catch {
    Write-Error "Failed to download gradle-wrapper.jar: $_"
    exit 1
}

# Create gradlew (Unix shell script)
$gradlewPath = Join-Path $projectDir "gradlew"
@"
#!/usr/bin/env sh
#
# Gradle start up script for UN*X
#

DEFAULT_JVM_OPTS='"-Xmx64m" "-Xms64m"'

APP_NAME="Gradle"
APP_BASE_NAME=\$(basename "\$0")

MAX_FD="maximum"

warn () {
    echo "\$*"
}

die () {
    echo
    echo "\$*"
    echo
    exit 1
}

cygwin=false
msys=false
darwin=false
nonstop=false
case "\$(uname)" in
  CYGWIN* )
    cygwin=true
    ;;
  Darwin* )
    darwin=true
    ;;
  MINGW* )
    msys=true
    ;;
  NONSTOP* )
    nonstop=true
    ;;
esac

CLASSPATH=\$APP_HOME/gradle/wrapper/gradle-wrapper.jar

if [ -n "\$JAVA_HOME" ] ; then
    if [ -x "\$JAVA_HOME/jre/sh/java" ] ; then
        JAVACMD="\$JAVA_HOME/jre/sh/java"
    else
        JAVACMD="\$JAVA_HOME/bin/java"
    fi
    if [ ! -x "\$JAVACMD" ] ; then
        die "ERROR: JAVA_HOME is set to an invalid directory: \$JAVA_HOME

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
    fi
else
    JAVACMD="java"
    which java >/dev/null 2>&1 || die "ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.

Please set the JAVA_HOME variable in your environment to match the
location of your Java installation."
fi

if [ "\$cygwin" = "false" -a "\$darwin" = "false" -a "\$nonstop" = "false" ] ; then
    MAX_FD_LIMIT=\$(ulimit -H -n)
    if [ \$? -eq 0 ] ; then
        if [ "\$MAX_FD" = "maximum" -o "\$MAX_FD" = "max" ] ; then
            MAX_FD="\$MAX_FD_LIMIT"
        fi
        ulimit -n \$MAX_FD
        if [ \$? -ne 0 ] ; then
            warn "Could not set maximum file descriptor limit: \$MAX_FD"
        fi
    else
        warn "Could not query maximum file descriptor limit: \$MAX_FD_LIMIT"
    fi
fi

if \$darwin; then
    GRADLE_OPTS="\$GRADLE_OPTS \"-Xdock:name=\$APP_NAME\" \"-Xdock:icon=\$APP_HOME/media/gradle.icns\""
fi

if [ "\$cygwin" = "true" -o "\$msys" = "true" ] ; then
    APP_HOME=\$(cygpath --path --mixed "\$APP_HOME")
    CLASSPATH=\$(cygpath --path --mixed "\$CLASSPATH")
    JAVACMD=\$(cygpath --unix "\$JAVACMD")
fi

exec "\$JAVACMD" \$DEFAULT_JVM_OPTS \$JAVA_OPTS \$GRADLE_OPTS "-Dorg.gradle.appname=\$APP_BASE_NAME" -classpath "\$CLASSPATH" org.gradle.wrapper.GradleWrapperMain "\$@"
"@ | Set-Content -Path $gradlewPath -Encoding UTF8

# Create gradlew.bat (Windows batch script)
$gradlewBatPath = Join-Path $projectDir "gradlew.bat"
@"
@if "%DEBUG%" == "" @echo off
@rem ##########################################################################
@rem
@rem  Gradle startup script for Windows
@rem
@rem ##########################################################################

@rem Set local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" setlocal

set DIRNAME=%~dp0
if "%DIRNAME%" == "" set DIRNAME=.
set APP_BASE_NAME=%~n0
set APP_HOME=%DIRNAME%

@rem Add default JVM options here. You can also use JAVA_OPTS and GRADLE_OPTS to pass JVM options to this script.
set DEFAULT_JVM_OPTS="-Xmx64m" "-Xms64m"

@rem Find java.exe
if defined JAVA_HOME goto findJavaFromJavaHome

set JAVA_EXE=java.exe
%JAVA_EXE% -version >NUL 2>&1
if "%ERRORLEVEL%" == "0" goto init

echo.
echo ERROR: JAVA_HOME is not set and no 'java' command could be found in your PATH.
echo.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation.
echo.
goto fail

:findJavaFromJavaHome
set JAVA_HOME=%JAVA_HOME:"=%
set JAVA_EXE=%JAVA_HOME%/bin/java.exe

if exist "%JAVA_EXE%" goto init

echo.
echo ERROR: JAVA_HOME is set to an invalid directory: %JAVA_HOME%
echo.
echo Please set the JAVA_HOME variable in your environment to match the
echo location of your Java installation.
echo.
goto fail

:init
@rem Get command-line arguments, handling Windows variants

if not "%OS%" == "Windows_NT" goto win9xME_args

:win9xME_args
@rem Slurp the command line arguments.
set CMD_LINE_ARGS=
set _SKIP=2

:win9xME_args_slurp
if "x%~1" == "x" goto execute

set CMD_LINE_ARGS=%*

:execute
@rem Setup the command line

set CLASSPATH=%APP_HOME%\gradle\wrapper\gradle-wrapper.jar

@rem Execute Gradle
"%JAVA_EXE%" %DEFAULT_JVM_OPTS% %JAVA_OPTS% %GRADLE_OPTS% "-Dorg.gradle.appname=%APP_BASE_NAME%" -classpath "%CLASSPATH%" org.gradle.wrapper.GradleWrapperMain %CMD_LINE_ARGS%

:end
@rem End local scope for the variables with windows NT shell
if "%OS%"=="Windows_NT" endlocal

:fail
exit /b 1
"@ | Set-Content -Path $gradlewBatPath -Encoding UTF8

Write-Host "Gradle wrapper generated successfully!"
Write-Host "You can now use .\gradlew.bat or .\gradlew to build the project."