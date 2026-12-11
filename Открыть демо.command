#!/bin/zsh
set -euo pipefail

sdk=${ANDROID_HOME:-${ANDROID_SDK_ROOT:-"$HOME/Library/Android/sdk"}}
adb="$sdk/platform-tools/adb"
emulator="$sdk/emulator/emulator"
apk="${0:A:h}/dist/DayPlan-demo.apk"
avd=DayPlan_API_35
port=5562
serial="emulator-$port"

fail() { print -u2 -- "$1"; exit 1; }
[[ -x "$adb" && -x "$emulator" ]] || fail "Не найден Android SDK в $sdk"
[[ -f "$apk" ]] || fail "Не найден файл $apk"

if ! "$adb" devices | grep -q "^${serial}[[:space:]]"; then
    "$emulator" -list-avds | grep -Fxq "$avd" || fail "Нет виртуального устройства $avd"
    log=$(mktemp -t dayplan-emulator)
    print -- "Открываю $avd. Журнал эмулятора — $log"
    nohup "$emulator" -avd "$avd" -port "$port" -no-snapshot -no-boot-anim \
        -no-audio -no-metrics -timezone Europe/Moscow -gpu auto >"$log" 2>&1 </dev/null &!
fi

deadline=$((SECONDS + 180))
until [[ $("$adb" -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r') == 1 ]]; do
    (( SECONDS < deadline )) || fail "За три минуты Android не загрузился. Установка отменена."
    sleep 2
done

name=$("$adb" -s "$serial" emu avd name | tr -d '\r' | sed -n '1p')
[[ "$name" == "$avd" ]] || fail "На порту $port другое устройство. Установка отменена."
"$adb" -s "$serial" install -r "$apk"
"$adb" -s "$serial" shell am start -n ru.dayplan.demo/ru.dayplan.MainActivity
