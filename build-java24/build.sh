#!/bin/bash
# Compila sqlpower-library y power-architect con el JDK instalado (sin Ant).
set -e
cd "$(dirname "$0")"; R=$(pwd -W)
L="$R/src/sqlpower-library"; A="$R/src/power-architect"; O="$R/out"
JC="javac -encoding UTF-8 -nowarn -g -Xmaxerrs 500 -J-Xmx2g"
P="-proc:only -processor ca.sqlpower.object.annotation.SPAnnotationProcessor"
F=${1:-all}
[ $F = all ] && rm -rf "$O" || rm -rf "$O"/{arch,archgen,tmp}
mkdir -p "$O"/{lib,apt,libgen,arch,archgen,tmp}
srcs(){ find "$1" -name "*.java" | sed "s/.*/\"&\"/" > "$2"; }
srcs "$L/src/main/java" "$O/lib.txt"; srcs "$L/src/apt/java" "$O/apt.txt"; srcs "$A/src/main/java" "$O/arch.txt"
if [ $F = all ]; then
echo "[1] biblioteca"; $JC -proc:none -cp "$L/lib/main/*" -d "$O"/lib @"$O"/lib.txt
echo "[2] procesador"; $JC -proc:none -cp "$O/lib;$L/lib/main/*" -d "$O"/apt @"$O"/apt.txt
echo "[3] generado biblioteca"; cd "$L"; $JC $P -cp "$O/lib;$O/apt;$L/lib/main/*" -s "$O"/libgen -d "$O"/tmp @"$O"/lib.txt
srcs "$O/libgen" "$O/libgen.txt"; $JC -proc:none -cp "$O/lib;$L/lib/main/*" -d "$O"/lib @"$O"/libgen.txt
cp -r "$L"/src/main/resources/. "$O"/lib/
fi
CP="$O/lib;$A/lib/*;$L/lib/main/*;$A/buildlib/*"
echo "[4] architect"; $JC -proc:none -cp "$CP" -d "$O"/arch @"$O"/arch.txt
echo "[5] generado architect"; cd "$A"; $JC $P -cp "$O/arch;$O/apt;$CP" -s "$O"/archgen -d "$O"/tmp @"$O"/arch.txt
srcs "$O/archgen" "$O/archgen.txt"; $JC -proc:none -cp "$O/arch;$CP" -d "$O"/arch @"$O"/archgen.txt
cp -r "$A"/src/main/resources/. "$O"/arch/
[ -f "$O/arch/log4j.properties" ] || cp "$A/src/main/resources/log4j.properties.example" "$O/arch/log4j.properties"
echo OK
