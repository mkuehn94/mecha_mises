# Zusammenarbeit

- Lokale Konfiguration, IDE-Dateien, Secrets und lokale Daten aus Git heraushalten. Insbesondere keine .gitignore, .mvn/, .idea/ oder .vscode/ einchecken. Lokale Ausschlüsse in .git/info/exclude pflegen.

- Features immer auf eigenen Branches entwickeln. Nur den vollständig grün geprüften Stand nach `master` übernehmen. Vorher alle Pflichtprüfungen einschließlich Mutationstests und Container-Build abwarten. Bei Änderungen am Integrationsstand erneut prüfen.
- Kleine, fachlich zusammenhängende Commits mit passenden Tests erstellen. Jeden eigenständig funktionsfähigen, grünen Teilschritt zeitnah integrieren. Keine Sammelmerges am Phasenende. Nachbarbranches bei gemeinsamen Änderungen früh aktualisieren.

- Antworte auf Deutsch und halte Chatnachrichten und Fortschrittsmeldungen so kurz wie möglich.
- Lege alle Pläne unter `docs/` ab und aktualisiere sie dort. Der aktuelle Projektplan liegt in `docs/PLAN.md`. Im Chat genügen der Link und wichtige offene Entscheidungen.
