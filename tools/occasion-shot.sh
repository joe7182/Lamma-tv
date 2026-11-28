#!/usr/bin/env bash
# Screenshot of Home on the emulator for one country, city, day and minute (debug builds).
#   tools/occasion-shot.sh OUT.png COUNTRY CITY YYYY-MM-DD MINUTE
# Used to check occasions such as the UAE National Day before they come (lamma_test_date).
set -e
. "$(dirname "$0")/../local-env.sh"
export MSYS_NO_PATHCONV=1
A="$ADB -s emulator-5554"
P=com.gathin.tvhome
$A shell am force-stop $P
$A shell "run-as $P sh -c 'f=shared_prefs/launcher_settings.xml; grep -v lamma_country \$f | grep -v lamma_city | grep -v lamma_test_minute | grep -v lamma_test_date | grep -v /map > \$f.new; echo \"    <string name=\\\"lamma_country\\\">$2</string>\" >> \$f.new; echo \"    <string name=\\\"lamma_city\\\">$3</string>\" >> \$f.new; echo \"    <string name=\\\"lamma_test_date\\\">$4</string>\" >> \$f.new; echo \"    <int name=\\\"lamma_test_minute\\\" value=\\\"$5\\\" />\" >> \$f.new; echo \"</map>\" >> \$f.new; mv \$f.new \$f'"
$A shell am start -n $P/.MainActivity >/dev/null
sleep 8
$A shell screencap -p /sdcard/lamma-shot.png
$A pull /sdcard/lamma-shot.png "$1" >/dev/null
$A shell rm /sdcard/lamma-shot.png
