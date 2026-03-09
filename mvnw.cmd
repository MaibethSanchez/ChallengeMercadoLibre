@REM ----------------------------------------------------------------------------
@REM Licensed to the Apache Software Foundation (ASF) under one
@REM or more contributor license agreements. See the NOTICE file
@REM distributed with this work for additional information
@REM regarding copyright ownership. The ASF licenses this file
@REM to you under the Apache License, Version 2.0 (the
@REM "License"); you may not use this file except in compliance
@REM with the License. You may obtain a copy of the License at
@REM
@REM     https://www.apache.org/licenses/LICENSE-2.0
@REM
@REM Unless required by applicable law or agreed to in writing,
@REM software distributed under the License is distributed on an
@REM "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
@REM KIND, either express or implied. See the License for the
@REM specific language governing permissions and limitations
@REM under the License.
@REM ----------------------------------------------------------------------------

@REM ----------------------------------------------------------------------------
@REM Apache Maven Wrapper startup batch script
@REM ----------------------------------------------------------------------------

@IF "%__MVNW_ARG0_NAME__%"=="" (SET "MVN_CMD=mvn.cmd") ELSE (SET "MVN_CMD=%__MVNW_ARG0_NAME__%")

@SET /P dummy=<NUL

@IF "%JAVA_HOME%" == "" (
  @ECHO Error: JAVA_HOME not found in your environment. >&2
  @ECHO Please set the JAVA_HOME variable in your environment to match the >&2
  @ECHO location of your Java installation. >&2
  @GOTO error
)

@IF NOT EXIST "%JAVA_HOME%\bin\java.exe" (
  @ECHO Error: JAVA_HOME is set to an invalid directory. >&2
  @ECHO JAVA_HOME = "%JAVA_HOME%" >&2
  @ECHO Please set the JAVA_HOME variable in your environment to match the >&2
  @ECHO location of your Java installation. >&2
  @GOTO error
)

@SET JAVA_EXE=%JAVA_HOME%\bin\java.exe

@SET WRAPPER_JAR="%~dp0.mvn\wrapper\maven-wrapper.jar"
@SET WRAPPER_LAUNCHER=org.apache.maven.wrapper.MavenWrapperMain

@SET WRAPPER_URL="https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar"

@IF EXIST %WRAPPER_JAR% (
    "%JAVA_EXE%" -cp %WRAPPER_JAR% %WRAPPER_LAUNCHER% %MAVEN_CONFIG% %*
) ELSE (
    "%JAVA_EXE%" -Dmaven.multiModuleProjectDirectory="%~dp0" "-Dmaven.wrapper.launcher=%WRAPPER_LAUNCHER%" "-Dmaven.wrapper.url=%WRAPPER_URL%" -cp "" "%WRAPPER_LAUNCHER%" --download-url %WRAPPER_URL% %MAVEN_CONFIG% %*
)

@GOTO end
:error
SET ERROR_CODE=1
:end
@ENDLOCAL & SET ERROR_CODE=%ERROR_CODE%

IF NOT "%MVNW_REPOURL%" == "" SET MVNW_REPOURL=
IF NOT "%MVNW_USERNAME%" == "" SET MVNW_USERNAME=
IF NOT "%MVNW_PASSWORD%" == "" SET MVNW_PASSWORD=

CMD /C EXIT /B %ERROR_CODE%
