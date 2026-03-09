#!/bin/sh
# ----------------------------------------------------------------------------
# Licensed to the Apache Software Foundation (ASF)
# Apache Maven Wrapper startup script
# ----------------------------------------------------------------------------

if [ -z "$JAVA_HOME" ] ; then
  if [ -x "$(command -v java)" ]; then
    JAVA_HOME=$(dirname "$(dirname "$(readlink -f "$(which java)")")")
  fi
fi

if [ -z "$JAVA_HOME" ] ; then
  echo "Error: JAVA_HOME not found. Please set JAVA_HOME to your Java 17+ installation." >&2
  exit 1
fi

JAVA_EXE="$JAVA_HOME/bin/java"

WRAPPER_JAR="$(dirname "$0")/.mvn/wrapper/maven-wrapper.jar"
WRAPPER_LAUNCHER="org.apache.maven.wrapper.MavenWrapperMain"
DOWNLOAD_URL="https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper/3.2.0/maven-wrapper-3.2.0.jar"

if [ -f "$WRAPPER_JAR" ]; then
    "$JAVA_EXE" -cp "$WRAPPER_JAR" "$WRAPPER_LAUNCHER" "$@"
else
    if command -v wget > /dev/null; then
        wget -q -O "$WRAPPER_JAR" "$DOWNLOAD_URL" || true
    elif command -v curl > /dev/null; then
        curl -o "$WRAPPER_JAR" -L "$DOWNLOAD_URL" || true
    fi
    if [ -f "$WRAPPER_JAR" ]; then
        "$JAVA_EXE" -cp "$WRAPPER_JAR" "$WRAPPER_LAUNCHER" "$@"
    else
        echo "Maven Wrapper JAR could not be downloaded. Please install Maven manually." >&2
        exit 1
    fi
fi
