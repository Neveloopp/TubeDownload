#!/usr/bin/env bash
##############################################################################
##  Gradle startup script for UN*X                                          ##
##############################################################################
DIRNAME=$(dirname "$0")
APP_BASE_NAME=$(basename "$0")
APP_HOME=$(cd "$DIRNAME" >/dev/null && pwd)
JAVA_OPTS="-Dfile.encoding=UTF-8"
exec "$JAVA_HOME/bin/java" $JAVA_OPTS -jar "$APP_HOME/gradle/wrapper/gradle-wrapper.jar" "$@"
