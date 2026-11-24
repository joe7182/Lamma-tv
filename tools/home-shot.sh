#!/usr/bin/env bash
# Screenshot of Home on the emulator for one country at one minute of the day (debug builds).
#   tools/home-shot.sh OUT.png COUNTRY CITY MINUTE      MINUTE -1 follows the real clock
set -e
. "$(dirname "$0")/../local-env.sh"
A="$ADB -s emulator-5554"
P=com.gathin.tvhome
$A shell am force-stop $P
$A shell "run-as $P sh -c 'f=shared_prefs/launcher_settings.xml; grep -v lamma_country \$f | grep -v lamma_city | grep -v lamma_test_minute | grep -v /map > \$f.new; echo \"    <string name=\\\"lamma_country\\\">$2</string>\" >> \$f.new; echo \"    <string name=\\\"lamma_city\\\">$3</string>\" >> \$f.new; echo \"    <int name=\\\"lamma_test_minute\\\" value=\\\"$4\\\" />\" >> \$f.new; echo \"</map>\" >> \$f.new; mv \$f.new \$f'"
$A shell am start -n $P/.MainActivity >/dev/null
sleep 7
$A exec-out screencap -p > "$1"
