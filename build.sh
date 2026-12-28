#!/bin/sh
# Uso: CPM_SRC=/caminho/CustomPlayerModels/src/shared/java CLASSPATH_FILE=cp.txt sh build.sh
# cp.txt = uma linha com os jars necessários (bibliotecas do Minecraft/Fabric/Mixin)
set -e
CP="$(cat "${CLASSPATH_FILE:-cp.txt}")"
rm -rf build && mkdir -p build/classes
javac --release 21 -encoding utf-8 -proc:none -implicit:none -cp "$CP" -sourcepath "$CPM_SRC" -d build/classes $(find src -name '*.java')
cp -r res/. build/classes/
jar cf build/kronalis-cpm-menu-1.0.3.jar -C build/classes .
