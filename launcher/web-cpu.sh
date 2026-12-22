#!/system/bin/sh
# Fire OS 7.1: process ticks and uptime both use centiseconds.
panel=com.fensoft.echopanel
lock=/data/local/tmp/echo-web-cpu.pid
if [ -f "$lock" ] && kill -0 "$(cat "$lock")" 2>/dev/null; then exit 1; fi
echo $$ > "$lock" || exit 1
trap 'rm -f "$lock"' EXIT
trap 'exit 0' TERM INT
previous=
while :; do
    pid=$(dumpsys -t 2 activity services "$panel" |
        sed -n 's/.*isolatedProc=ProcessRecord{[^ ]* \([0-9]*\):[^ ]*:sandboxed_process[0-9]*\/.*/\1/p' | head -1)
    if [ -n "$pid" ] && [ -r "/proc/$pid/stat" ] && pidof "$panel" >/dev/null; then
        read uptime rest < /proc/uptime
        now=${uptime%.*}${uptime#*.}
        set -- $(cat "/proc/$pid/stat")
        if [ "$#" -ge 22 ] && [ "$1" = "$pid" ]; then
            ticks=$((${14}+${15}))
            if [ "$previous" = "$pid:${22}" ]; then
                am broadcast --user 0 --receiver-registered-only -a "$panel.WEB_CPU" -p "$panel" \
                    --ei pid "$pid" --ei used "$((ticks-last))" --ei elapsed "$((now-time))" >/dev/null
            fi
            previous="$pid:${22}"
            last=$ticks
            time=$now
        fi
    else
        previous=
    fi
    sleep 10
done
