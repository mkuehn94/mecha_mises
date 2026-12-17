# Sicherung und Wiederanlauf

## Vorbereitung

Der Server benötigt Python 3 mit SQLite-Unterstützung, GnuPG und den installierten Helfer `/usr/local/sbin/mecha-backup`. Für den Timer zusätzlich systemd und einen separaten, vertrauenswürdigen Sicherungsspeicher unter `/mnt/mecha-backup` verwenden. Der Timer prüft den Mount vor jedem Lauf. Den privaten Entschlüsselungsschlüssel, die Produktionskonfiguration und insbesondere den Schlüssel zur Tokenverschlüsselung separat sichern. Der öffentliche Schlüssel genügt dem Server.

1. Den geprüften öffentlichen Empfängerschlüssel in den GPG-Schlüsselbund von root importieren. Den vollständigen Fingerabdruck unabhängig vergleichen. In `/etc/mecha-backup.conf` die Zeile `BACKUP_FINGERPRINT=<Fingerabdruck>` hinterlegen, Eigentümer root und Modus 0600.
2. Den Helfer über `deploy/setup-server.sh` installieren. Die beiden Dateien `deploy/backup/mecha-backup.{service,timer}` nach `/etc/systemd/system/` kopieren. Nach `systemctl daemon-reload` mit `systemctl start mecha-backup.service` eine Probesicherung ausführen. Der Ziel-Mount muss Hardlinks unterstützen.
3. Das Archiv isoliert wiederherstellen und prüfen. Dann `systemctl enable --now mecha-backup.timer` ausführen. Täglich um 03:00 UTC mit bis zu 15 Minuten Streuung entsteht eine neue verschlüsselte Momentaufnahme einschließlich bestätigter WAL-Änderungen. Sie enthält keine extern gespeicherten Geheimnisse.
4. Letzten erfolgreichen Lauf, Archivgröße, freien Platz und Aufbewahrung überwachen. Zugriff auf den Ziel-Mount getrennt kontrollieren. Auf dem Ziel vor Löschung geschützte Generationen vorhalten. Ein GPG-Empfänger allein belegt keine Herkunft des Archivs. Wiederherstellung regelmäßig wiederholen.

## Wiederherstellung ab Migration V16

1. Deployments und Timer pausieren. Notstopp setzen, Dienst anhalten und sicherstellen, dass kein zweiter Prozess die Datenbank verwendet. Aktuelles Datenverzeichnis vollständig aufbewahren. Originaldaten niemals mit einem älteren Stand überschreiben.
2. Auf einem vertrauenswürdigen Wiederherstellungssystem die Herkunft des Archivs prüfen. In einem leeren, geschützten Verzeichnis `mecha-backup restore ARCHIV.gpg /pfad/neu/mecha-mises.db` ausführen. Bei Entschlüsselungsfehlern, inkonsistenten Daten oder einer fehlenden Stopptabelle bricht das Programm ab. Es überschreibt keine vorhandene Zieldatei.
3. Die geprüfte SQLite-Datei geschützt auf den Server übertragen und ein frisches Datenverzeichnis mit passendem Eigentümer (Container-UID 10001) verwenden. Keine WAL- oder SHM-Dateien anderer Stände kopieren. Passende App-Version, Schlüssel und Konfiguration bereitstellen. Vor dem Start `mecha-backup guard /opt/mecha_mises/data/mecha-mises.db` ausführen. Der Helfer setzt den globalen Notstopp und deaktiviert Polling und Vollautomatik des aktiven Kontos.
4. Nach dem Start im Dashboard Notstopp und Account prüfen. Alle seit dem Sicherungszeitpunkt veröffentlichten Antworten mit dem Verlauf auf X abgleichen. Auch offene Freigaben, unbekannte Ausgänge, widerrufene API-Schlüssel, Abmeldungen und bereits verbrauchte Budgets abgleichen. Alte Schlüssel vor der Freigabe widerrufen. Ungeklärte Antworten gesperrt lassen. Keine wiederhergestellte Freigabe blind erneut senden.
5. Erst nach dokumentiertem Abgleich den Notstopp lösen. Zuerst Halbautomatik prüfen. Danach Polling, gegebenenfalls Vollautomatik, Timer und Deployments freigeben. Bei Fehlern den Dienst wieder anhalten.

## Fehlgeschlagenes Release

Der automatische Rollback bewahrt das fehlgeschlagene Datenverzeichnis getrennt für den Abgleich auf. Er startet den vorherigen Container erst nach erfolgreichem Setzen des Notstopps. Fehlt diese Funktion wie bei Schema V7, bleibt der Dienst aus. In diesem Fall die gesicherte Datenbank **offline** mit einer bereits geprüften Version mit Notstopp migrieren. Dabei externe Aufrufe sperren. Vor dem normalen Start Schritt 3 bis 5 ausführen.

## Lokale Probe

`deploy/backup/test-recovery` verwendet temporäre Schlüssel, die echten Migrationen und Testdaten. Die Probe prüft unter anderem den Wiederanlauf mit offenem WAL, ein beschädigtes Archiv und die Sperre vor V16. Sie verschickt keine Nachrichten und benötigt keinen laufenden Dienst.
