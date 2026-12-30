#!/bin/bash
cd "$(dirname "$0")"; J=$(ls -d dl/jdk25/jdk-25*); export PATH="$PWD/$J/bin:$PWD/dl/wix/bin:$PATH"; rm -rf installer; mkdir installer
jpackage --type exe --name "SQL Power Architect" --app-image "image/SQL Power Architect" --app-version 2.3.0 --vendor "Version modificada (GPLv3)" --description "SQL Power Architect 2.3.0 (modificado)" \
 --license-file src/power-architect/LICENSE --file-associations stage/assoc.properties --win-per-user-install --win-dir-chooser --win-menu --win-shortcut \
 --install-dir "SQL Power Architect 2.2" --win-upgrade-uuid 7b0c6a52-3f0e-4d3b-9a55-2f6c1d8e4b21 --dest installer
