# Externer Health-Check

Auf einem unabhängigen Host mit Python 3 den Monitor einmal pro Minute als eigenen Benutzer starten. Der Bot-Server darf dabei vollständig offline sein. Der Monitor benötigt keine Bot-Datenbank. Die Telegram-Konfiguration des Monitors ist absichtlich unabhängig von der laufenden App.

In einer nur für diesen Benutzer lesbaren Datei `/etc/mecha-monitor.env` die vier Variablen `HEALTH_URL` (öffentliche HTTPS-Adresse einschließlich `/mecha_mises/actuator/health`), `TELEGRAM_TOKEN`, `TELEGRAM_CHAT_ID` und `MONITOR_STATE` (absoluter Dateipfad in einem beschreibbaren privaten Verzeichnis) setzen. Werte shellgerecht quoten.

Beispiel für die Crontab des Monitor-Benutzers:

~~~cron
* * * * * set -a; . /etc/mecha-monitor.env && flock -n "$MONITOR_STATE.lock" python3 /opt/mecha-monitor/monitor.py
~~~

Zwei erfolglose Prüfungen lösen einen Alarm aus. Beim ersten erfolgreichen Abruf folgt die Entwarnung. Fehlgeschlagene Zustellungen werden wiederholt. Betriebsprobe ohne Internet oder Telegram-Versand:

~~~sh
python3 -B -m unittest discover -s deploy/monitor
~~~
