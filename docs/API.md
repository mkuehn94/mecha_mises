# Administration ohne Browser

Der [OpenAPI-Vertrag](openapi.yaml) beschreibt Eingaben, Antworten und Rechte pro Aufruf. Alle Pfade in der Tabelle sind relativ zu `/mecha_mises/api/v1`. Jeder Request braucht `Authorization: Bearer <Schlüssel>`. Die UI-Sitzung gewährt keinen REST-Zugriff.

## Erster Schlüssel

Im Tab **Schlüssel** erstellen oder einmalig lokal an einem interaktiven Terminal ausführen. Die SQLite-Datei muss bereits migriert sein und einen Admin enthalten.

```sh
java -jar target/mecha-mises.jar --first-api-key /absoluter/pfad/zur/datenbank.db
```

Benutzernamen, kommagetrennte Rechte (Standard `READ`), Gültigkeit in Tagen (1–365) und Adminpasswort eingeben. Für weitere Schlüssel per REST braucht der erste zusätzlich `KEYS`. Die Ausgabe erscheint einmal. Direkt im Secret-Manager ablegen. Nach der ersten Ausstellung bleibt die lokale Einrichtung gesperrt, auch bei Widerruf oder Ablauf. Weitere Schlüssel können angemeldete Administratoren in der UI erstellen.

## Beispiele

[admin.py](admin.py) benötigt Python 3. Es fragt den Schlüssel verdeckt ab oder liest ihn aus `MECHA_API_KEY`. Für entfernte Instanzen `MECHA_API_URL` auf die vollständige HTTPS-Basis inklusive `/api/v1` setzen. Lokal gilt standardmäßig `http://127.0.0.1:8080/mecha_mises/api/v1`. Die CLI folgt keinen Weiterleitungen und wiederholt keine Anfragen automatisch. Ausgaben beim Erstellen oder Rotieren von Schlüsseln enthalten das neue Secret und dürfen nicht in Logs gelangen.

```sh
python3 docs/admin.py GET /overview
python3 docs/admin.py GET '/queues?page=0'
python3 docs/admin.py GET '/stats?days=7'
echo '{"theme":"night"}' | python3 docs/admin.py PUT /theme --json
echo '{"automatic":false}' | python3 docs/admin.py POST /chat --json
```

Mit der zurückgegebenen Chat-ID und demselben Schlüssel testen. Das kann LLM-Kosten verursachen. Die Testunterhaltung greift nicht auf X zu.

```sh
echo '{"text":"Was ist Inflation?"}' | python3 docs/admin.py POST "/chat/$ID/ask" --json
python3 docs/admin.py GET "/chat/$ID"
```

## Abdeckung

GET benötigt `READ`, außer bei der Schlüsselverwaltung. Änderungen mit `version` oder `revision` auf den zuletzt gelesenen Stand beziehen. Bei Konflikten neu lesen und Änderungen prüfen.

| UI-Funktion | Lesen mit GET | Änderungen | Schreibrecht |
|---|---|---|---|
| Adminprotokoll | `/audit?page=1` | – | – |
| Übersicht, Diagramme | `/overview`, `/stats` | – | – |
| Aktualisierung, Queue-Seitengröße und Protokollaufbewahrung | `/settings/overview` | PUT `/settings/overview` | CONFIGURE |
| Queues und Verarbeitung | `/queues`, `/queues/{id}` | – | – |
| Darstellung | `/theme` | PUT `/theme` | CONFIGURE |
| Betrieb und Notstopp | `/operations` | POST `/operations`, `/operations/stop` | OPERATE |
| Meldungen und Telegram | `/operations/alerts` | PUT `/operations/alerts`, POST `/operations/alerts/{id}/ack`, `/operations/alerts/test` | OPERATE |
| Entwürfe und Verlauf | `/drafts`, `/drafts/finished`, `/ignored` | POST `/drafts/{id}/edit`, `/drafts/{id}/deny` | REVIEW |
| Erneute Bearbeitung | `/failed?page=1` | POST `/drafts/{id}/regenerate`, `/mentions/{id}/reprocess` | REVIEW |
| Veröffentlichung auf X | `/drafts` | POST `/drafts/{id}/post` | PUBLISH |
| Nachprüfung auf X | `/drafts/checks` | POST `/drafts/{id}/check` | REVIEW |
| Zeitplan der Nachprüfung | `/settings/reconciliation` | POST `/settings/reconciliation` | CONFIGURE |
| Antwortregeln und Kosten | `/settings`, `/settings/spending`, `/persona` | POST auf denselben Pfaden | CONFIGURE |
| LLM-Anbieter | `/models/provider` | PUT `/models/provider` | CONFIGURE |
| Modelle und Wikis | `/models`, `/models/instructions`, `/wikis` | POST auf denselben Pfaden | CONFIGURE |
| Testchat | `/chat`, `/chat/{id}` | POST `/chat`, `/chat/{id}/ask`, `/chat/{id}/{message}/review`, `/chat/{id}/{message}/decide` | REVIEW |
| Grenzfälle | `/cases` | POST `/cases` | REVIEW |
| Prüfregeln | `/cases` | POST `/cases/policy` | CONFIGURE |
| X-Verbindung | `/x/status` | POST `/x/connect`, `/x/callback`, `/x/disconnect` | OPERATE |
| Schlüssel | `/keys` mit KEYS | POST `/keys`, `/keys/{id}/rotate`, DELETE `/keys/{id}` | KEYS |

**Echte Nebenwirkungen.** Automatik und Veröffentlichung können auf X posten. Der Versand erfordert `--request-id UUID` für den Header `Idempotency-Key`. Pro Auftrag dieselbe UUID verwenden. Bei unklarem Ausgang vor einer bewussten Wiederholung mit `retry: true` den Versand prüfen. Die Nachprüfung sucht auf X und veröffentlicht nichts. Auch `NOT_FOUND` schließt eine bereits gesendete Antwort nicht sicher aus. Der Telegram-Test verschickt eine echte Nachricht.

## Grenzen und Prüfung

- Login und Logout gehören zur Browser-Sitzung. REST authentifiziert jeden Aufruf einzeln. Charts werden als Daten geliefert. Die UI rendert die Grafik.
- X setzt die Zustimmung des Kontoinhabers voraus. Die von `/x/connect` gelieferte URL öffnen und den erhaltenen Code samt State innerhalb von zehn Minuten mit demselben Schlüssel an `/x/callback` senden.
- Testunterhaltungen sind an die aufrufende Identität gebunden. Ein Schlüssel und ein Browser-Login haben getrennte Verläufe.
- `python3 docs/check_api.py` (mit PyYAML) gleicht Pfade und Methoden der aktuell verwendeten Spring-Annotationen ab und prüft Pfadparameter, eindeutige Operationsnamen und Referenzen. Der statische Vergleich prüft weder Laufzeitrechte noch die tatsächlichen JSON-Antworten.
- Bei jedem `mvn verify` vergleicht `ApiContractTest` alle registrierten REST-Routen, Parameter, Eingaben, Erfolgscodes und Rückgabetypen mit OpenAPI. Jede Route durchläuft die echte Filterkette ohne Schlüssel und mit je einem Testschlüssel pro Einzelrecht. Der Test endet vor der Fachaktion.
- Alle GET-Antworten werden zusätzlich mit MockMvc und einer lokalen Testdatenbank gegen das Schema geprüft. Der Modellkatalog ist simuliert. Für Schreiboperationen gibt es ergänzende fachliche Tests. Externe Dienste werden im Vertragstest nicht aufgerufen.

## Wiki-Verbindungen

`GET /api/v1/wikis` liefert die vier Verbindungen mit `server.language` (DE, EN) und `server.protocol` (REST, MCP). Die Version gilt nur für die gewählte Kombination. Beim Schreiben über `POST /api/v1/wikis` liegen `protocol` und `language` direkt im Anfrageobjekt. Für ältere Clients gilt ohne Protokoll MCP. Die vollständigen Felder stehen in [WikiForm](openapi.yaml).

`SAVE` speichert eine Verbindung. `PING`, `SEARCH` und `PAGE` testen genau diese Verbindung. `TOOLS` gibt es nur für MCP. Bei REST entsprechen die Einträge `ping`, `wiki_search` und `wiki_get` den Aktionen `GET health`, `POST search` und `GET page`. Das Protokoll steht bei jeder Abfrage im Feld `protocol`.
