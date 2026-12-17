# Umsetzungsplan für parallele Arbeit

[PLAN.md](PLAN.md) beschreibt das gewünschte Verhalten. Diese Datei regelt die Ausführung. Die IDs bleiben für Folgearbeiten stabil.

## Stand und Abnahme

- Die Grundlagen wurden auf separaten Branches zusammengeführt. Darauf folgten Funktionserweiterungen, UI, API und die gemeinsamen Szenarien. Der Entwurf A04 wurde direkt als FreeMarker-Oberfläche umgesetzt. Einen separaten HTML-Prototyp gibt es nicht.
- Die Build-Prüfungen umfassen ArchUnit, Spotless, PMD, JaCoCo für isolierte Application-Tests, PIT und den Container-Build. Die Browserprüfungen in `ci/browser` verwenden den gepackten Server mit isolierter SQLite-Datenbank und prüfen auch das Loginmotiv bei 360 und 1440 Pixeln.
- `HeadlessRoundTest` prüft unter anderem 250 Mentions, Wiederaufnahme nach Ausfall, A → B → A, Fristablauf, Automatik, Grenzfälle und den Abgleich auf Seite vier. `LegacyUpgradeTest` beginnt mit einem Datenbestand aus V7. Wiederherstellung und Ausfallmonitor haben lokale Tests unter `deploy/`.
- `python3 docs/check_api.py` vergleicht die Controller-Pfade mit [OpenAPI](openapi.yaml). `ApiContractTest` prüft die Zugriffsrechte der 60 Operationen und die Antwortschemata der 27 GET-Operationen mit MockMvc. Fachliche Tests ergänzen die Schreibzugriffe.
- Die Admin-Oberfläche und die [REST-API](API.md) unterstützen Anbieterwechsel, Wiederaufnahme fehlgeschlagener Fälle und neue Entwürfe mit Versionsverlauf. Eine Neugenerierung löst keinen Versand aus. Das Änderungsprotokoll zeigt Zeitpunkt, Akteur, Route und HTTP-Status ohne Anfrageinhalt.
- Der Verlauf unterscheidet unter anderem Limitprüfung, Klassifikation, Wiki-Suche, Entwurf, Validierung und Überarbeitung. Die Übersicht zeigt den Polling-Status und verlinkt auf die Kosten.
- Die [Browserprüfungen](../ci/browser/README.md) decken Deutsch und Englisch, beide Farbpaletten, 320 bis 1440 Pixel sowie Betrieb mit und ohne JavaScript ab. Zwei Tabs prüfen konkurrierende Änderungen. F5 nach Freigabe darf keinen zweiten Versand auslösen. Die Kontrastprüfung erfasst ausgewählte Elemente. Eine vollständige WCAG-Prüfung steht aus.

### Vor öffentlichem Betrieb

Die lokale Abnahme simuliert externe Dienste. Auf dem Zielsystem sichere Anmeldedaten, zweiten Faktor (lokal über `ADMIN_TOTP_SECRET`), Schlüssel, externen Monitor, Telegram-Ziel und verschlüsseltes Sicherungsziel einrichten. Die [Wiederherstellung](operations/recovery.md) dort proben. Bei pausiertem Polling Anbieter und Wikis im Testchat prüfen, Preise und Reservierungen auf die verwendeten Modelle abstimmen und erst nach Freigabe X aktivieren.

Die folgenden Tabellen beschreiben den ursprünglichen Zuschnitt und die Abhängigkeiten.

## Kopiervorlage für einen Einzelauftrag

~~~text
Übernimm ausschließlich Aufgabe <ID> aus docs/UMSETZUNGSPLAN.md.
Arbeite im zugewiesenen Worktree auf Branch <branch> ab <commit>.
Lies AGENTS.md, die gemeinsame Abnahme, deine Tabellenzeile und den passenden
Abschnitt in docs/PLAN.md. Prüfe zuerst, ob die genannten Vorarbeiten existieren.
Schreibe zuerst einen Test für das geforderte Verhalten. Implementiere dann
die kleinste vollständige Änderung. Ändere ausschließlich deinen Bereich.
Keine echten X-Aufrufe, bezahlten Dienste, Nachrichten oder Deployments.
Fehlt ein Vertrag, melde den benötigten Typ, die Methode und ein Beispiel.
Erfinde keinen zweiten Vertrag. Arbeite an unabhängigen Tests weiter.
Committe jeden getesteten Teilschritt separat. Melde integrierbare Commits sofort
mit ID, Commit-Hash, geänderten Dateien, Testergebnissen und offenen Punkten.
Kein Merge oder Push nach master. Keine Änderungen an den Planungsdateien.
~~~

## Arbeitsweise und Dateigrenzen

1. Der Koordinator setzt den Basiscommit und vergibt je ID einen eigenen Branch und Worktree. Beispiel für einen bereits versionierten Plan: `git worktree add -b feature/a01 ../mm-a01 HEAD`. Vor dem Verteilen prüfen, dass beide Pläne und AGENTS.md im Worktree liegen. Bei unversionierten Dokumenten diese separat mitgeben.
2. Nur der Koordinator integriert geprüfte Ergebnisse auf einem Integrationsbranch. Pro Abhängigkeit zählt ein integrierter Commit, keine mündliche Fertigmeldung. Bei Konflikten den Dateieigentümer beauftragen. Keine fremden Änderungen überschreiben.
3. Pfade für Java beziehen sich auf `src/main/java/zone/ancap/mechamises` und die gespiegelten Tests. Vor B01 gelten die alten Paketnamen. Danach benennt die Tabelle Kontext und Teilbereich. Beispiel für `answering/poll` sind `application/answering/service/poll` und `infrastructure/answering/adapter/out/poll`. Bestehende Klassen nur dort ändern, wo die Zeile sie ausdrücklich nennt.
4. Schnittstellen und gemeinsame Datentypen gehören C01. Flyway gehört C02, die globalen Spring-Konfigurationen C03 und Z01. Neue fachliche Beans in eigenen lokalen Konfigurationen verdrahten. Änderungen an gemeinsamem Code als konkrete Anforderung an den Eigentümer melden. Keine parallelen Änderungen an `pom.xml`, globalen YAML-Dateien oder vorhandenen Migrationen.
5. Jede UI-Aufgabe Uxx besitzt ihre eigenen Controller, Templates unter `templates/<bereich>/`, CSS/JS unter `static/<bereich>/`, DE/EN-Texte und OpenAPI-Fragmente nach C04. Gemeinsames Layout, Navigation und Ressourcenregistrierung gehören C04, danach Z01. Jede Funktion serverseitig und über REST an denselben Eingangsport anbinden. Keine Geschäftslogik duplizieren.
6. Aufgaben mit mehreren Schritten jeweils in der angegebenen Reihenfolge bearbeiten. Bei knappem Kontext nach einem grünen Teilschritt übergeben. Im Übergabetext exakt nennen, welcher Test als Nächstes fehlt. Für weitere Parallelität darf der Koordinator je U-Aufgabe HTML und REST auf zwei getrennte Klassen und Tests aufteilen.

## Kleine Commits und häufige Merges

- Eine Aufgaben-ID ist eine Zuständigkeit, keine Merge-Einheit. Pro Commit eine nachvollziehbare Änderung mit passenden Tests. Mechanische Verschiebungen, fachliche Änderungen und unabhängige Aufräumarbeiten trennen. Beispiel für D09: zuerst Modellliste abrufen, dann Ausfälle behandeln, dann Modellzuordnung anwenden.
- Der Koordinator prüft jeden eigenständig nutzbaren Teilschritt sofort gegen den aktuellen Stand. Abhängige Änderungen in kleinen Schritten auf dem Integrationsbranch zusammenführen. Unabhängige, vollständige Änderungen nach grüner Pflichtpipeline direkt per Fast-Forward nach `master` übernehmen. Weder auf das gesamte Arbeitspaket noch auf Z05 warten. Unfertige Funktionen bleiben inaktiv.
- Integrationen nacheinander durchführen. Nach jeder Übernahme betroffene Branches zeitnah aktualisieren. Bei Konflikten beide Änderungen zusammen mit den Eigentümern prüfen und die Tests beider Seiten wiederholen. Keine pauschale Übernahme einer Konfliktseite.
- Z01 und Z05 sind zusätzliche Gesamtabnahmen. Die gemeinsame Verdrahtung und die Prüfungen für `master` erfolgen bereits bei jedem kleinen Integrationsschritt. Während des Strukturumbaus gelten die Architekturprüfungen für den jeweiligen Stand. Sobald sich der geprüfte Commit ändert, die Pflichtpipeline erneut ausführen.

## A · Sechs unabhängige Vorarbeiten

| ID | Nach | Schreibbereich und Auftrag | Nachweis |
|---|---|---|---|
| A01 | – | Build, Workflows, README, Dockerfile, Wrapper und lokale Ausschlüsse. Erst direkten Maven-Build mit Java 25 prüfen, dann Wrapper und lokale Dateien aus der Versionierung nehmen. Bestehende Test- und Coverage-Basis erfassen. | Frischer Checkout ohne lokale Dateien baut. Lokale Dateien bleiben erhalten. |
| A02 | – | Nur Architekturtests und Fixtures. Bestehende Regeln aktiv lassen. Neue Regeln für die drei Schichten an kleinen gültigen und ungültigen Beispielen vorbereiten. | Jedes Verbot scheitert am passenden Gegenbeispiel, auch leere Schicht, vierte Wurzel und Kontextzyklus. |
| A03 | – | Nur bestehender Admin-Login und zugehörige Tests. Fehler 999 mit gespeicherten Zielen untersuchen. Nur bei reproduziertem Fehler Verhalten ändern. | Login direkt und über geschützte Seite führt zum gültigen Ziel. Kein Rücksprung auf die Fehlerseite. |
| A04 | – | Nur `docs/design/`. Eigenständiger HTML/CSS-Entwurf mit Beispieldaten für Übersicht, Queue, Detail und Tag/Nacht. Keine Build- oder App-Dateien. | Helles und dunkles Layout bei 360 und 1440 px, Tastaturbedienung und lange deutsche Texte prüfen. |
| A05 | – | Nur `src/test/resources/scenarios/`. Synthetische X-, Wiki- und Modellantworten sowie erwartete Ergebnisse für die Abnahmefälle unten anlegen. | Gültige JSON-Dateien, feste IDs und Zeitpunkte, keine echten Daten. |
| A06 | – | Nur `docs/operations/`. Aus vorhandenem Deploy-Skript einen Ablauf für Ausfall, Rollback, Backup und Wiederanlauf ableiten. | Reihenfolge, Prüfungen, Abbruchbedingungen und Schutz vor erneutem Versand dokumentiert. |

## B · Struktur einmal zentral ändern

| ID | Nach | Schreibbereich und Auftrag | Nachweis |
|---|---|---|---|
| B01 | A01, A02, A03 | Exklusiv den Java-Baum umziehen. Erst Typzuordnung erstellen, dann Pakete und Imports verschieben, Ports trennen, Root bereinigen, Architekturtests auf echte Klassen schalten. Keine fachlichen Änderungen. | Genau drei Pakete und Startklasse. Alle bisherigen Tests sowie neue ArchUnit-Regeln grün. |
| B02 | B01 | Nur Build und CI. JaCoCo für isolierte Application-Tests, Komplexitätsgrenze 10, Mutationstests für Domain und Application, Berichte und Pflichtprüfungen einrichten. | Leere Messung und Grenzwertverletzung scheitern in einem Testlauf. Bestehende Lücken mit Klasse und Zeile melden. |
| B03 | B01 | Nur Unit-Tests unter `application/answering`. Screening, Komposition, Limits, Wiederholungen und Review ohne Spring absichern. | Erfolgs-, Abbruch- und Fehlerpfade einschließlich ausbleibender Nebenwirkungen geprüft. |
| B04 | B01 | Nur übrige Application-Unit-Tests. Wiki, Token-Erneuerung, Login und weitere vorhandene Anwendungsfälle absichern. | Fehlerfälle und Zeitgrenzen mit kontrollierter Uhr geprüft. |

B02 bis B04 können parallel zu C laufen. Vor der ersten Feature-Integration die gemeinsame grüne Basis aus B01–B04 prüfen. Befunde aus B02 jeweils dem Eigentümer der betroffenen Klasse zuweisen. Keine Schwellenwerte zur Umgehung senken.

## C · Gemeinsame Schnittstellen

| ID | Nach | Schreibbereich und Auftrag | Nachweis |
|---|---|---|---|
| C01 | B01 | Gemeinsame Java-Verträge. Bestehende Ports zuerst inventarisieren. Pro Kontext benötigte Eingaben, Ergebnisse und Fehler für D, E und U festlegen. Signaturen und minimale Testdoubles liefern. | Alle Verbraucher kompilieren. Beispiel je Vertrag, keine Infrastrukturtypen oder Kontextzyklen. |
| C02 | C01 | Nur neue Flyway-Migrationen ab V8 und Migrationstests. Kontozuordnung, Cursor, Verläufe, Versand, Einstellungen, Schlüssel und getrennte Testdaten in kleinen Migrationen anlegen. SQL-Spalten und Schlüssel für D dokumentieren. | Leere DB und V7-Kopie migrieren. Quellen, Kosten und Entwürfe erhalten. Unklare Altdaten für Versand gesperrt. |
| C03 | C01 | Nur gemeinsame Spring-Konfiguration, `application.yaml` und Konfigurationstests. Uhr, aktive Verbindung und getrennte Live-/Test-Verdrahtung vorbereiten. | Kontext startet ohne X-Zugang. Testpfad erhält keine X-Clients. |
| C04 | B01, A04 | FreeMarker-Layout, globale Styles, Navigation, Übersetzungs- und OpenAPI-Fragmente, Beispielseite. Tag/Nacht gemäß Designvorgaben unten. | Zwei Beispielmodule parallel einbindbar. Umschalten funktioniert ohne JS. |
| C05 | B01, A05 | Nur Testhilfen außerhalb der Produktion. Feste Uhr, isolierte SQLite-Testdateien, HTTP-Stubs mit Aufrufzähler sowie deterministische Fehlerfolgen. | Tests laufen ohne Internet, auch bei paralleler Ausführung. |

### Festlegungen vor der Aufteilung

- C01 liefert eine kurze Tabelle unter `docs/contracts/` mit Paket, Methodensignatur, Verantwortlichem und Beispiel. Keine universelle Basisklasse. Fachliche IDs bleiben im jeweiligen Kontext. Andere Kontexte kommunizieren über Application-Verträge.
- Für jede Verarbeitung Herkunft LIVE oder TEST, Konto beziehungsweise Testunterhaltung, Mention-ID, ursprünglichen Zeitpunkt und Vorgangs-ID mitführen. Ein Test benötigt kein X-Konto. Die Herkunft darf sich niemals ändern.
- Ein Poll enthält Zeitfenster und Seitenfortschritt. Ein Verarbeitungsschritt enthält Start, Ende, Status, Versuch und gegebenenfalls Fehler, Kosten und nächsten Versuch. Der fachliche Zustand bestimmt die Queue. Die Zeitleiste ist kein zweiter Besitzer des Zustands.
- Schreibaktionen prüfen erwartete Version, Konto und gegebenenfalls Idempotenzschlüssel. Keine lange SQLite-Transaktion um externe Aufrufe. Bei nur einer Verbindung keine verschachtelte zweite Verbindung anfordern.
- Sobald C01 integriert ist, können D-Aufgaben ihre Logik und Unit-Tests gegen Testdoubles beginnen. SQL-Adapter erst gegen C02 abschließen. U-Aufgaben dürfen mit C01 und C04 gegen Beispielantworten beginnen. Ihre endgültige Abnahme braucht die in der Tabelle genannten echten Funktionen.

## D · Unabhängige Fachaufgaben

D01 bis D14 brauchen C01, C02, C03 und C05 für die Abnahme. D15 braucht A06 und C02. Innerhalb der Tabelle gibt es keine weiteren Abhängigkeiten. Je Zeile zuerst Fachregeln mit Unit-Tests, dann Adapter mit Integrationstests. Nachbarbereiche über die Verträge simulieren.

| ID | Eigentum und konkrete Änderung | Entscheidender Test |
|---|---|---|
| D01 | `xaccount` ohne Web-Controller sowie `XAccess`. Verbindung, Token und Erneuerung an Konto und Verbindungsversion binden. | Wechsel A → B während Token-Erneuerung überschreibt B nicht. |
| D02 | `answering/inbox`, JdbiInbox, JdbiIgnoredMentions. Konto, Herkunft, Zeit, Wiederholungen und endgültige Ablehnungen speichern. | Gleiche Mention für A und B getrennt. Testdaten nie in Live-Abfragen. |
| D03 | `answering/poll`, XMentions und XPosts. Seiten lesen, Elternbeiträge zuordnen und Fortschritt mit Mentions atomar speichern. | 250 Mentions auf drei Seiten, Abbruch auf Seite 3, Tokenverlust und Neustart ohne Lücken oder Duplikate. |
| D04 | `answering/review`, Draft, JdbiDrafts und ReviewDrafts. Entwurfsversionen, Bearbeiten, Freigabe und Ablauf. | Veraltete Freigabe nach Bearbeitung scheitert. Nur geprüfte Version versendbar. |
| D05 | `answering/publication` und XReplies. Sendeversuche und paginierte Nachprüfung implementieren. Nur dieser Bereich darf den X-Schreibclient aufrufen. | Timeout, Antwort auf Seite 4, Neustart und Budgetpause führen zu keinem zweiten Post. |
| D06 | `answering/settings`, JdbiAnsweringSettings, JdbiReplyPrompts. Versionierte Einstellungen, Modus, Notstopp und Persona mit Defaults und Änderungsverlauf. | Ungültige Änderungen abweisen. Neustart erhält Werte. Wechsel zur Automatik versendet keine Altentwürfe. |
| D07 | `audit`, `policy`, LimitCheck und XPrices. Budget reservieren, abrechnen, Tageswechsel und kontobezogene Limits prüfen. | Zwei konkurrierende Reservierungen überschreiten das Budget nicht. Reale Testkosten zählen global genau einmal. |
| D08 | `knowledge` und WikiLiterature. Zwei getrennte MCP-Konfigurationen, Ping, Tooltest, Suchprotokoll und Fundstellen. | DE ausgefallen, EN arbeitet weiter. Endpunktwechsel sendet keinen alten Schlüssel. Aufgezeichnete Parameter stimmen mit Stub überein. |
| D09 | `inference`, ModelJobs, ModelInput und ReplyPrompt. Live-Modellliste beim Anbieter abrufen, letzten erfolgreichen Stand vorhalten. Modell und Prompt je Aufgabe aus D06 verwenden, einschließlich Grenzfallprüfung. Modell-ID, Kosten und Fehler liefern. | Anbieter-Stub liefert wechselnde Listen, Ausfall und entfernte IDs. Für alle vier Aufgaben die gesendete Modell-ID vor und nach Änderung prüfen. Kein stiller Ersatz. Timeout und unvollständige Antworten testen. |
| D10 | `answering/language`, Language, MentionScreening und Triage. Sprache, direkte Ansprache und Abmeldung ermitteln. | DE → DE, EN → EN, unklar → EN. Zitat oder Elternbeitrag überstimmt nicht den Autor. |
| D11 | `answering/trace`. Polls, Schritte und Versuche aufzeichnen, Unterbrechungen erkennen, Aufbewahrung umsetzen. | Langsamer Wiki-Schritt vor Abschluss sichtbar. Frühere Versuche bleiben erhalten. Keine Secrets im Protokoll. |
| D12 | `answering/escalation`. Grenzfälle einem Menschen oder Prüfmodell zuweisen. Ergebnis und Übernahme versionieren. | Späte Modellantwort nach manueller Übernahme ignorieren. Unklarer Fall bleibt offen. |
| D13 | `admin/keys` und SecurityConfiguration. REST-Zugang, Rechte, Rotation, Widerruf, einmalige Ausgabe, CLI-Ersteinrichtung und Audit. | 401 und 403 unterscheiden, Rechteausweitung verhindern, UI-Login und Formularschutz erhalten. |
| D14 | `answering/chat`. Lokaler Eingang, lokale Unterhaltung, Antwortspeicher und simulierte Veröffentlichung. | Chat ohne X-Konto, mit Antworten auf frühere Nachrichten. Kein Zugriff auf Live-Cursor oder Live-Versand. |
| D15 | Nur `deploy/backup/`, `deploy/monitor/` und Betriebsanleitung. Verschlüsselte Sicherung, isolierte Wiederherstellung und unabhängige Telegram-Überwachung vorbereiten. | Restore mit Testdaten. Simulierter Totalausfall und Wiederanlauf erzeugen je eine Meldung am Stub. |

Für gemeinsam benötigte Kosten-, Status- und Konfigurationsdaten bleiben D07, D11 und D06 die jeweiligen Eigentümer. Andere Aufgaben rufen ihre Ports auf.

## E · Abläufe verbinden

| ID | Nach | Eigentum und Auftrag | Abnahme |
|---|---|---|---|
| E01 | D01, D02, D03, D06, D07, D08, D11 | AnswerMentions, MentionPolling, PollingPace und PollingConfiguration. Dynamischen Abruf, Rückstau und Zeitlimit verbinden. | Pausieren und Fortsetzen ohne Neustart. Bei beiden Wikis offline keine neuen bezahlten Reads. |
| E02 | D02, D04, D06–D12 | HandleMention und ReplyComposer. Screening, Sprache, Suche, Generierung, Validierung und Grenzfälle zu einem Ablauf verbinden. | Einzelner Fehler blockiert keine anderen Mentions. Fehlende Belege landen auch ohne Entwurf in der Prüfqueue. |
| E03 | D01, D04–D07, D10–D12 | `answering/dispatch`. Unmittelbar vor Versand Konto, Modus, Version, Alter, Budget, Abmeldung, Originalpost und Notstopp prüfen. | Bei genau 24 Stunden, Kontowechsel, Abmeldung oder Notstopp keine Veröffentlichung. Bereits gestartete Versuche weiter abgleichen. |
| E04 | E02, E03, D14 | `answering/simulation`. Produktiven Ablauf mit lokalen Ein- und Ausgängen verbinden. | Beide Modi, Grenzfälle, Neustart und Fehler mit null X-Anfragen. Identische Wiki- und Modellparameter bei gleichen Eingaben. |
| E05 | D02, D04, D05, D07, D11, D12 | `answering/overview`. Queue-Listen, Zeitleisten und aggregierte Statistiken aus lokalem Zustand lesen. | Zähler entsprechen Filterlisten. Fehlende Historie ist keine Null. Keine externen Zugriffe. |
| E06 | D06, D07, D11, D12 | `answering/notifications`. Aktive Anomalien, Entwarnungen, Telegram-Meldungen und geplante Pausen. | Wiederholte Fehler bündeln, behobene Vorfälle archivieren. Gelesene aktive Ausfälle bleiben sichtbar. |
| E07 | D05, D06, D15 | Nur `deploy/deploy-mecha-mises` und Wiederanlaufsteuerung unter `answering/recovery`. Versand nach Restore und Rollback bis zum Abgleich sperren. | Fehlgeschlagenes Release simulieren. Kein paralleler Versand und keine Wiederholung bereits gesendeter Antworten. |

## U · Admin-UI und REST parallel

Alle Zeilen benötigen C04 und D13 zur Abnahme. Die letzte Spalte nennt zusätzliche Abhängigkeiten. Vorhandene Controller und ihre zugehörigen Templates gehören jeweils der angegebenen Zeile. Neue Seiten und API-Routen zunächst ohne Änderung der zentralen Navigation erstellen. Pro Zeile einen Test mit und einen ohne JavaScript sowie einen REST-Test für dieselbe Aktion liefern.

| ID | Bereich | Ergebnis | Nach |
|---|---|---|---|
| U01 | overview, PageController für Home, home.ftlh | Live-Status, letzter Poll, alle Queue-Zähler, Meldungen, direkte Links. Login unverändert lassen. | E01, E05, E06 |
| U02 | queues | Filter, Poll-Details, Warteschlangen, Wiedervorlage, einzelne Zeitleiste mit allen Versuchen und Kosten. | E05 |
| U03 | stats | Sechs Diagramme aus PLAN.md, Zeitraumfilter, Vergrößerung, Wertetabelle und Drilldown. | E05 |
| U04 | review, ReviewController, drafts/finished/ignored | Bearbeiten, Versionen, Freigabe, Ablehnung, Verlauf und unsichere Veröffentlichungen prüfen. | E03 |
| U05 | cases | Grenzfälle übernehmen, Quellen prüfen, Modell beauftragen und Ergebnis freigeben. | E02, E03 |
| U06 | chat | Testchat mit Antwortverlauf, Bearbeitung, deutlicher Testkennzeichnung und realen Modellkosten. | E04 |
| U07 | wikis | MCP-Server konfigurieren, Testsuche, Treffer und Abfragen bis zur Mention verfolgen. | D08, D11 |
| U08 | settings, AnsweringSettingsController und PersonaController | Laufzeitwerte aus PLAN.md Abschnitt 5, Persona, Modus, Notstopp und Rücksetzen. Live-Modellliste beim Öffnen und manuell aktualisieren. Vier unabhängige Auswahllisten, Abrufstatus und fehlende IDs anzeigen. Zuordnungen per Formular und REST speichern und nach Neustart prüfen. | D06–D09, D12 |
| U09 | keys | API-Schlüssel, Rechte, Rotation, Widerruf, letzte Nutzung und einmalige Anzeige. | D13 |
| U10 | account, XConnectionController | Konto verbinden oder trennen, Status, bestätigter Kontowechsel, OAuth-Rückkehr und Abmeldeliste. | D01, D10 |
| U11 | alerts | Vorfälle, Verlauf, Telegram-Ziel, Schwellenwerte und Testmeldung. | E06 |

### Designvorgaben für C04 und alle U-Aufgaben

- **Tag, Nacht, System** im Kopfbereich. Standard ist die Systempräferenz. Manuelle Auswahl als Benutzerpräferenz speichern, serverseitig beim ersten Rendern anwenden und per REST anbieten. Ohne JS funktioniert ein Formular, mit JS wechselt die Ansicht sofort. Kein heller Blitz beim Laden im Nachtmodus.
- Ein gemeinsames visuelles System mit ruhigen Flächen, klarer Typografie, gut lesbaren Zahlen und einer Akzentfarbe. Tagsüber helle, nachts tiefblaue Flächen. Farben, Abstände und Fokusrahmen zentral über CSS-Variablen steuern. Status immer auch mit Text oder Symbol vermitteln.
- Auf der Übersicht zuerst Kontoname, Modus, Notstopp und aktive Störungen, dann Queue-Zähler und kompakte Diagramme. Desktop mit mehreren Spalten, Mobilansicht einspaltig. Zeitverläufe als serverseitiges SVG mit verlinkter Detailseite. JavaScript darf diese im Dialog öffnen.
- Gemeinsame Filter und Zeitangaben, verständliche Leerzustände, sichtbarer letzter Aktualisierungszeitpunkt. Keine verlorenen Eingaben oder springende Listen beim Aktualisieren. Animationsreduktion des Systems respektieren.
- Abnahme mit Tastatur, sichtbarem Fokus, mindestens 4,5:1 Kontrast für normalen Text, langen deutschen und englischen Beschriftungen, hell und dunkel, 360 und 1440 px, mit und ohne JavaScript. Keine extern geladenen Schriftarten oder Skripte nötig.

## Z · Gemeinsame Abnahme

| ID | Nach | Verantwortungsbereich und Prüfergebnis |
|---|---|---|
| Z01 | B02–B04, E01–E07, U01–U11 | Koordinator verbindet Layout, Navigation, Übersetzungen, Spring-Beans, Settings und OpenAPI. Jede UI-Aktion einer REST-Operation und einem Test zuordnen. Fehlende Funktionen an Eigentümer zurückgeben. |
| Z02 | Z01 | Browser-Tests in eigenem Testverzeichnis. Beide Sprachen, Themes und JS-Modi, Diagramme, F5 nach Freigabe, laufende Aktualisierung während der Bearbeitung. |
| Z03 | Z01 | Headless-Tests in eigenem Testverzeichnis. Konto A → B → A, Poll mit 250 Mentions, Grenzfall, Modellfreigabe, Moduswechsel, Testchat, Entzug von Rechten und identische Wiederholung eines Schreibaufrufs. |
| Z04 | Z01 | Betriebsprobe in isolierter Umgebung. V7-Migration, Wiederherstellung, Budgetende, Ablauf bei 24 h, Timeout nach Versand, Nachweis auf Seite 4 und Ausfallmonitor. Keine echten externen Aktionen. |
| Z05 | Z02, Z03, Z04 | Koordinator prüft endgültigen Commit auf aktuellem master. Frischer Checkout, Java 25, `mvn clean verify`, Mutationstests und Container-Build. Berichte prüfen und erst nach vollständigem Erfolg denselben Commit übernehmen. |

### Gemeinsame Abnahme für jedes Paket

- Vor Änderungen vorhandene Tests des Bereichs ausführen. Nach Änderungen gezielte Tests, etwa `mvn -Dtest=ReviewDraftsTest test`, danach `mvn verify`. Bis A01 den vorhandenen Wrapper verwenden. Rein dokumentarische Pakete auf Pfade, Links und Vollständigkeit prüfen.
- Tests müssen das Verhalten prüfen, insbesondere verbotene Nebenwirkungen. Keine echten Schlüssel, produktiven Datenbanken oder Internetdienste in der Testsuite. Zeit mit fester Uhr prüfen. Migrationen ab V8 nie rückwirkend verändern, sobald sie integriert sind.
- Anwendungslogik ohne Frameworks, Komplexität maximal 10 pro Methode, Ziel 100 % Unit-Abdeckung. Mindestwerte aus PLAN.md einhalten. Fehlgeschlagene Prüfungen mit Befehl und Ursache protokollieren. Kein Paket als fertig melden, solange sein Abnahmetest fehlt.
- Neue fachliche Funktionen erst für Nutzer aktivieren, wenn die zugehörigen HTML- und REST-Wege gemeinsam geprüft sind. Bei einem geänderten Integrationscommit alle Pflichtprüfungen neu starten. Kein ungeprüfter Stand gelangt auf master.
