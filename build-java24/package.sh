#!/bin/bash
# Empaqueta: app-image y despues instalador .exe (necesita WiX 3 en dl/wix/bin)
set -e
cd "$(dirname "$0")"; W=$(pwd -W); export PATH="$PWD/dl/wix/bin:$PATH"
rm -rf stage/app image installer tmpjp; mkdir -p stage/app/jdbc installer
cp src/power-architect/lib/*.jar stage/app/; cp src/sqlpower-library/lib/main/*.jar stage/app/; rm -f stage/app/junit* stage/app/hamcrest*
cp stage/jdbc/*.jar stage/app/jdbc/; cp src/power-architect/LICENSE stage/app/LICENSE.txt; cp MODIFICACIONES.txt stage/app/
jar --create --file stage/app/sqlpower_library.jar -C out/lib .
printf 'Class-Path: jdbc/\nMain-Class: ca.sqlpower.architect.swingui.ArchitectFrame\n' > stage/mf.txt
jar --create --file stage/app/architect.jar --manifest stage/mf.txt -C out/arch .
printf 'extension=architect\nmime-type=application/x-sqlpower-architect\ndescription=Proyecto de SQL Power Architect\n' > stage/assoc.properties
jpackage --type app-image --name "SQL Power Architect" --app-version 2.1.0 --vendor "Version modificada (GPLv3)" --description "SQL Power Architect 2.1.0 (modificado)" \
 --input stage/app --main-jar architect.jar --main-class ca.sqlpower.architect.swingui.ArchitectFrame --icon src/power-architect/src/main/resources/icons/architect.ico \
 --add-modules java.se,jdk.charsets,jdk.crypto.cryptoki,jdk.unsupported,jdk.localedata,jdk.security.auth,jdk.net,jdk.zipfs,jdk.accessibility --jlink-options "--strip-debug --no-header-files --no-man-pages" \
 --java-options "--enable-native-access=ALL-UNNAMED" --java-options "-Xmx1g" --dest image 2>&1 || exit 1
echo IMAGEN_OK
