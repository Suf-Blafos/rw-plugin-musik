#!/bin/bash
# Simulator: Ersatzklassen + Plugin + Test bauen, frischen Plugin-Ordner anlegen, Test laufen lassen
set -e
S=/home/claude/music/sim
rm -rf $S/build && mkdir -p $S/build/stubs $S/build/plugin
javac -nowarn -d $S/build/stubs $(find $S/stubs -name "*.java") 2>&1 | grep -v Picked || true
javac -nowarn -cp $S/build/stubs -d $S/build/plugin /home/claude/music/plugin/src/musik/*.java $S/test/SimTest.java 2>&1 | grep -v Picked || true
rm -rf /tmp/musiksim && mkdir -p /tmp/musiksim/music/server/Lizenzen /tmp/musiksim/music/players/UID_X
cp -r /home/claude/music/out/models /tmp/musiksim/models
cp -r /home/claude/music/release/Musik-1.0/Musik/icons /tmp/musiksim/icons
cp /home/claude/music/release/Musik-1.0-e/Musik/music/*.mp3 /tmp/musiksim/music/server/
echo "Lizenz" > /tmp/musiksim/music/server/Lizenzen/lizenz.txt
java -Djava.awt.headless=true -cp $S/build/stubs:$S/build/plugin musik.SimTest "/tmp/Mein Lieblingslied.mp3" 2>&1 | grep -v Picked
