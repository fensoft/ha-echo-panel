#!/system/bin/sh
# Optional ADB companion for Fire OS 7.1. Runs as shell until reboot.
# Only Echo Panel can resume its subscription; ECS may restart HDS sooner.
package=com.amazon.knight.hds
panel=com.fensoft.echopanel
lock=/data/local/tmp/echo-hds.pid
if [ -f "$lock" ] && kill -0 "$(cat "$lock")" 2>/dev/null; then exit 1; fi
echo $$ > "$lock" || exit 1
trap 'rm -f "$lock"' EXIT
trap 'exit 0' TERM INT
last_pid=
hot=0
while :; do
    pid=$(pidof "$package")
    if [ -n "$pid" ] && pidof "$panel" >/dev/null && [ -r "/proc/$pid/stat" ]; then
        read uptime rest < /proc/uptime
        # /proc/uptime has two decimal places; Fire OS exports 100 ticks/s.
        now=${uptime%.*}${uptime#*.}
        set -- $(cat "/proc/$pid/stat")
        if [ "$#" -ge 15 ] && [ "$1" = "$pid" ]; then
            ticks=$((${14}+${15}))
            if [ "$pid" = "$last_pid" ]; then
                elapsed=$((now-last_time))
                used=$((ticks-last_ticks))
                if [ "$elapsed" -gt 0 ] && [ "$elapsed" -le 1500 ] && [ $((used*100)) -ge $((elapsed*90)) ]; then
                    hot=$((hot+elapsed))
                else
                    hot=0
                fi
                if [ "$hot" -ge 6000 ] && [ "$(pidof "$package")" = "$pid" ]; then
                    log -p w -t EchoHDSWatch "HDS >=90% of one core for 60s; stopping PID $pid"
                    am force-stop --user 0 "$package"
                    hot=0
                    last_pid=
                    sleep 300
                    continue
                fi
            else
                hot=0
            fi
            last_pid=$pid
            last_time=$now
            last_ticks=$ticks
        else
            last_pid=
        fi
    else
        last_pid=
    fi
    sleep 10
done
