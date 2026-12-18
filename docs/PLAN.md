# Mecha Mises – Umsetzungsplan

## Umsetzungsstand am 18. Dezember 2026

Die Anwendung enthält die drei DDD-Schichten, eine kontogebundene SQLite-Verarbeitung, die Admin-Oberfläche und die [REST-API](API.md). Die folgenden Abschnitte halten die Anforderungen und Abnahmekriterien fest. Der [Umsetzungsplan](UMSETZUNGSPLAN.md) dokumentiert den Prüfstand und die noch offenen Punkte.

Für eine erste Prüfung ohne X die Live-Abfrage pausieren und den Testchat verwenden. Echte Modellaufrufe können Geld kosten. Die Vollautomatik ist anfangs ausgeschaltet. Unklare Sendungen ausschließlich nachprüfen. Ein erneuter Versand erfordert eine bewusste Entscheidung.

Die Anmeldeseite verwendet ein lokal ausgeliefertes, neu generiertes Motiv nach visuellen Vorbildern von [MoltRepublic](https://moltrepublic.ai/) und [MoltRepublic Wikis](https://wikis.moltrepublic.ai/). Der Browser lädt dafür keine Daten von diesen Seiten.

## Einstieg in die Admin-Oberfläche

Die Seitenleiste gliedert sich in Überblick, KI & Wissen, Antworten und Verwaltung. Symbole ergänzen die Beschriftungen. Lokale Roboterkrabben illustrieren die Seitenköpfe im Tag- und Nachtmodus.

Unter **KI & Wissen → LLM-Anbieter** (`/models/provider`) lassen sich die HTTPS-Basisadresse einer OpenAI-kompatiblen API, Zeitlimit und Schlüssel zur Laufzeit ändern. Bei einem Adresswechsel muss der Schlüssel ersetzt oder entfernt werden. Zum Speichern des Schlüssels muss auf dem Server `TOKEN_ENCRYPTION_KEY` eingerichtet sein. Anschließend unter **Modellzuordnung** die aktuelle Liste abrufen und die Aufgaben verteilen. Nach einem Anbieterwechsel die bestehenden Zuordnungen prüfen.

## Lokale Dateien aus Git heraushalten

Lokale Konfiguration, Wrapper, IDE-Dateien, Datenbanken, Secrets und Build-Ausgaben bleiben außerhalb von Git. In neuen Klonen richtet `ci/check-local-files --setup` die Ausschlüsse in `.git/info/exclude` ein. Die CI prüft die versionierten Pfade. Der Build verwendet Java 25 und direkt installiertes Maven.

## Betrieb

Eine aktive Anwendungsinstanz mit SQLite im WAL-Modus und persistentem Datenverzeichnis. Auch bei Deployments darf nur eine Instanz verarbeiten. Regelmäßige Sicherungen und getestete Wiederherstellung vorsehen.

## Verbindliche DDD-Struktur und ArchUnit

Vor den fachlichen Erweiterungen die Paketstruktur umstellen. Unter `zone.ancap.mechamises` sind exakt diese vier Einträge erlaubt:

~~~text
zone.ancap.mechamises
├── MechaMisesApplication.java
├── domain/
├── application/
└── infrastructure/
~~~

Jeder andere Typ gehört eindeutig zu genau einer der drei Schichten, einschließlich Records, Interfaces, Enums und verschachtelter Klassen. Die fachlichen Kontexte bleiben als Unterpakete innerhalb der Schichten erhalten, etwa `domain.answering`, `application.answering` und `infrastructure.answering`.

- **domain** enthält fachliche Modelle und Regeln. Ausschließlich Abhängigkeiten zum JDK und zur eigenen Fachdomäne.
- **application** enthält Anwendungsfälle und Ports. Keine Abhängigkeit zu Infrastruktur, Bootstrap, Spring, Jdbi oder externen SDKs.
- **infrastructure** enthält Adapter, Controller, Persistenz, Scheduler, externe Clients und Konfiguration. `DatabaseConfiguration` nach `infrastructure.config` verschieben. `MechaMisesApplication` dient ausschließlich dem Start.
- **Migration.** `<kontext>.domain` und `<kontext>.application` in die jeweilige Schicht verschieben, `<kontext>.adapter` nach `infrastructure.<kontext>`. Root-`package-info.java` entfernen und Dokumentation aktualisieren. Tests spiegeln ihre Schicht. ArchUnit-Tests und absichtlich regelwidrige Test-Fixtures außerhalb von `zone.ancap.mechamises` unterbringen.
- **ArchUnit als Build-Schranke.** Alle Produktionsklassen ungefiltert importieren. Exakte Wurzelstruktur, Vorhandensein aller drei Schichten und eindeutige Zuordnung jedes Typs prüfen. Zusätzlich den Quellbaum auf unerlaubte Dateien und Verzeichnisse prüfen, die im Bytecode nicht sichtbar sind.
- **Bestehende Regeln erhalten.** Kontextunabhängigkeit der Domänen und Zyklenfreiheit zwischen Kontexten über alle drei Schichten prüfen. Dazu nach dem zweiten Paketsegment unterhalb der Wurzel gruppieren. Alte Suchmuster und pauschales `allowEmptyShould(true)` ersetzen. Positive und negative Testfälle für sämtliche Regeln, insbesondere viertes Paket, zusätzliche Root-Klasse, leere Schicht und verbotene Abhängigkeiten.
- **Abnahme.** `./mvnw clean verify` mit Architektur-, Fach- und Spring-Kontexttests. Erst nach erfolgreicher Strukturmigration neue Funktionen ergänzen.

### Ports und Adapter benennen

Das Paket beschreibt die technische Rolle, der Typname die Aufgabe. Keine generischen Suffixe wie `Port` oder `Adapter`. Auch `UseCase` und `Service` nicht routinemäßig anhängen.

- `application.<kontext>.port.in` enthält die Schnittstellen der Anwendungsfälle, `application.<kontext>.service` deren Implementierungen.
- `application.<kontext>.port.out` benennt benötigte Fähigkeiten, etwa `ReplyPublisher`.
- `infrastructure.<kontext>.adapter.in` enthält UI, REST und Scheduler. `infrastructure.<kontext>.adapter.out` benennt konkrete Implementierungen etwa als `XReplyPublisher` und `TestChatReplyPublisher`. Die Verdrahtung liegt in `infrastructure.<kontext>.config`.

### Lesbarkeit und kognitive Komplexität

- Jede Methode beantwortet eine klare Frage oder erledigt eine zusammenhängende Aufgabe. Der Hauptablauf eines Anwendungsfalls soll von oben nach unten verständlich sein, ohne ständig zwischen Hilfsmethoden zu springen.
- Sonderfälle früh behandeln. Im Normalfall höchstens zwei Ebenen verschachteln. Komplexe Bedingungen fachlich benennen. Einfache Schleifen bevorzugen, wenn verschachtelte Streams oder Lambdas schwerer zu lesen sind.
- Namen aus der Fachsprache verwenden. Kommentare erklären Gründe und überraschende Regeln. Keine künstliche Aufteilung nur zur Verbesserung einer Kennzahl.
- Vorgeschlagene CI-Grenze für die kognitive Komplexität pro Methode in allen drei Schichten: 10. Bestehende Überschreitungen erfassen und beim Umbau vereinfachen. Verhaltensänderungen mit Tests ausschließen.
- Im Review prüfen, ob eine mit dem Code unvertraute Person den Normalfall, die Abbruchbedingungen und die Nebenwirkungen direkt erklären kann.

### Unit-Tests der Application-Schicht

Ziel sind 100 % Zeilen- und Zweigabdeckung der fachlichen Anwendungslogik. Vorgeschlagene Mindestwerte für den Build sind 95 % Zeilen und 90 % Zweige über die gesamte Application-Schicht. Nach der ersten Messung höhere erreichte Werte als neue Untergrenze übernehmen.

- Vor der Paketmigration die bestehende Abdeckung unter `<kontext>.application` erfassen. Nach der Migration mit JaCoCo unter `zone.ancap.mechamises.application..` messen. Der Build muss auch bei leerer Klassenauswahl oder fehlenden Messdaten scheitern.
- Nur isolierte Unit-Tests der Application-Schicht in diese Messung einbeziehen. Eigene Ausführung mit separaten JaCoCo-Daten. Spring-, Architektur- und Integrationstests laufen unabhängig davon. HTML-Bericht pro Klasse sowie XML für CI erzeugen. Grenzwerte in `./mvnw verify` prüfen.
- Anwendungsfälle über ihre öffentlichen Eingangsports mit echten Domänenobjekten prüfen. Ausgangsports durch einfache In-Memory-Implementierungen oder gezielte Testdoubles ersetzen. Zeit über `Clock` steuern. Kein Spring-Kontext, keine Datenbank, kein Netzwerk und keine realen Wartezeiten.
- Pro Anwendungsfall Erfolgsweg, Grenzwerte, Ablehnungen, Fehler und Wiederholungen abdecken. Ergebnisse, Zustandsübergänge und ausbleibende Nebenwirkungen prüfen. Pflichtfälle sind etwa kein Doppelversand, kein Versand nach Kontowechsel oder Notstopp und kein X-Zugriff aus dem Testchat.
- Für jede Fehlerkorrektur einen Regressionstest ergänzen. Ungetestete Zweige im Review begründen und gezielt schließen. Keine fachlichen Klassen für bessere Kennzahlen ausschließen.

### Pflichtprüfungen in der Build-Pipeline

Kleine, zusammenhängende Commits mit Tests erstellen. Eigenständig fertige Teilschritte laufend integrieren und nach grüner Pflichtpipeline einzeln übernehmen. Die [Arbeitsweise für parallele Branches](UMSETZUNGSPLAN.md#kleine-commits-und-häufige-merges) gilt für alle Arbeitspakete.

Features ausschließlich auf eigenen Branches entwickeln. Vor Übernahme nach `master` den vollständigen Integrationsstand mit dem aktuellen `master` prüfen. Formatierung, Unit-, Architektur-, Integrations- und Mutationstests, Abdeckung, Komplexität und Container-Build müssen erfolgreich abgeschlossen sein. Fehlende, abgebrochene oder noch laufende Pflichtprüfungen blockieren die Übernahme.

Mutationstests für Domain und Application als verpflichtenden CI-Job auf dem Integrationskandidaten ausführen und den Bericht je Commit archivieren. Nur den geprüften Commit per Fast-Forward nach `master` übernehmen. Bei zwischenzeitlichen Änderungen an `master` oder am Kandidaten neu integrieren und alle Prüfungen wiederholen. Branchschutz entsprechend konfigurieren, Force-Pushes sperren und Release-Anleitung in der README korrigieren.

Bei jedem Branch-Push, Pull Request und Release-Tag müssen CI und Release über `./mvnw verify` alle Unit-, ArchUnit- und Integrationstests ohne externe Dienste ausführen. Nur ausdrücklich gekennzeichnete Live-Tests mit echten Diensten laufen separat. Fehlgeschlagene oder fehlende Pflicht-Testläufe, unterschrittene Abdeckung und überschrittene Komplexitätsgrenzen stoppen den Build vor Image-Veröffentlichung und Deployment. Test- und Abdeckungsberichte auch bei Fehlern als CI-Artefakte bereitstellen.

## REST-API und Tab „API-Schlüssel“

Jede bestehende und künftige Admin-Funktion erhält gleichzeitig eine versionierte JSON-API unter `/mecha_mises/api/v1`. UI und REST nutzen dieselben Anwendungsfälle, Berechtigungen, Validierungen und Audit-Einträge. Headless-Clients brauchen keine Browser-Sitzung.

- **Umfang.** Alle Anzeigen und Aktionen einschließlich Diagrammdaten, Meldungen, Queues, Polls, Verarbeitungsschritten, Grenzfällen, Entwurfsbearbeitung, Versand, Nachprüfung, Historie, Kontoverbindung, Betriebsmodus, Notstopp, Einstellungen, Persona, Modellen, Wiki-Tests, Protokollen und Schlüsselverwaltung.
- **Eigener Tab „API-Schlüssel“.** Schlüssel benennen, erzeugen, Rechte und Ablaufdatum festlegen, rotieren und sofort widerrufen. Liste mit Präfix, Status, Ersteller, Erstellungsdatum und letzter Nutzung. Den vollständigen Schlüssel nur bei der Ausgabe anzeigen. Diese Schlüssel getrennt von den Zugangsdaten externer Anbieter verwalten.
- **Zugriff.** Alle Admin-REST-Endpunkte verlangen einen gültigen Schlüssel im Header `Authorization: Bearer <key>` über HTTPS im Betrieb. Nur einen Prüfwert speichern. Keine Schlüssel in URLs, Logs oder späteren Antworten. Fehlende, abgelaufene und widerrufene Schlüssel mit 401 ablehnen, fehlende Rechte mit 403.
- **Rechte.** Lesen, Entwürfe bearbeiten, veröffentlichen, Betrieb steuern, Konfiguration ändern und Schlüssel verwalten getrennt vergeben. Standardmäßig nur Lesen. Schlüsselverwaltung ausdrücklich freischalten. Kein Schlüssel darf weitergehende Rechte oder längere Gültigkeit delegieren. Aktionen mit Schlüssel-ID protokollieren.
- **Ersteinrichtung.** Ersten Schlüssel nach Admin-Anmeldung im Tab oder einmalig per lokalem CLI-Befehl erzeugen. X-OAuth-Start und Verbindungsstatus per API anbieten. Die erstmalige Zustimmung bei X bleibt ein externer Schritt.
- **Automatisierung.** Filter, Pagination, stabile Fehlercodes und Vorgangs-IDs für längere Aktionen. Schreibkonflikte und unerwartete Kontowechsel erkennen. Wiederholte Freigaben und Versandversuche mit demselben Idempotenzschlüssel dürfen keine doppelte Aktion auslösen.
- **Abnahme.** OpenAPI-Spezifikation und Beispiele mitliefern. Jede UI-Aktion einer API-Operation zuordnen. In Integrationstests Rechte, Rotation, Widerruf, identische Ergebnisse und einen vollständigen Ablauf vom Poll bis zur simulierten Veröffentlichung ohne Weboberfläche prüfen.

## Sprache der Bot-Antworten

Bei einer Erwähnung von `@mecha_mises` bestimmt der vom Autor verfasste Text der aktuellen Mention die Antwortsprache. Deutsche Fragen beantwortet der Bot auf Deutsch, englische auf Englisch. Bei unklarer, nicht unterstützter oder gemischter Sprache ohne eindeutigen Schwerpunkt gilt Englisch. Die Sprache der Admin-UI hat keinen Einfluss.

Die gewählte Sprache steuert die BM25-Wiki-Auswahl, Antwortgenerierung und Modellprüfung. Im Testchat gelten dieselben Regeln. Die Zeitleiste zeigt Sprache und gegebenenfalls den Rückgriff auf Englisch. Unit-Tests decken beide Sprachen, mehrdeutige Kurztexte, Sprachmischungen und anderssprachige Elternbeiträge ab.

## FreeMarker mit optionalem JavaScript

- Die gesamte Admin-UI bleibt serverseitig mit FreeMarker gerendert. Alle Funktionen sind über HTML-Links und Formulare ohne JavaScript bedienbar, einschließlich Testchat, Entwurfsbearbeitung, Schlüsselverwaltung und vergrößerter Diagramme als eigene Detailseiten.
- Ohne JavaScript laden „Aktualisieren“ oder F5 den aktuellen Stand. Filter, Zeitraum und Seitennummer stehen in der URL. Nach schreibenden Formularen auf eine GET-Seite weiterleiten, damit F5 keine Aktion wiederholt.
- Mit JavaScript aktualisieren sich Queues, Verarbeitungsschritte und Meldungen automatisch. Fokus, Filter und ungespeicherte Eingaben bleiben erhalten. Bei Verbindungsfehlern letzten erfolgreichen Stand anzeigen und manuelles Aktualisieren anbieten.
- Browser-Tests mit und ohne JavaScript ausführen. Insbesondere prüfen, dass F5 keine Antwort doppelt veröffentlicht und automatische Updates keine laufende Bearbeitung überschreiben.

## Admin-Tab „Testchat“

Fragen wie auf X stellen und die Antwort im selben Chat lesen, auch ohne verbundenes X-Konto. Keine X-Zugangsdaten erforderlich. Der Testchat funktioniert bei pausiertem Polling.

- **Chatfenster.** Neue Unterhaltung starten, Nachricht als simulierte Mention senden und auf einzelne Beiträge antworten. Lokale IDs, Autor, Bot-Handle und Elternbeitrag bilden den Kontext wie bei echten Mentions ab. Anders als auf X erhält das Modell bei Rückfragen die ganze bisherige Unterhaltung, soweit sie in die maximale Lesemenge passt. Die letzte Antwort ist als Bezug vorausgewählt.
- **Produktiver Ablauf.** Lokale Mention direkt in die reguläre Verarbeitung einspeisen. Dieselben Regeln für Triage, Sprachwahl, Klassifikation, Suchbegriffe, BM25-Wikis, Persona, Antwortmodell, Validierung und Grenzfälle verwenden. Keine parallele Chat-Promptlogik. Im Chat den aktuellen Schritt und bei ausbleibender Antwort den Grund anzeigen.
- **Freigabe.** In Vollautomatik erscheint die fertige Antwort direkt im Chat. In Halbautomatik kann der Admin den Entwurf im Chat bearbeiten und mit „Im Testchat antworten“ freigeben. Grenzfälle mit demselben Prüfmodell oder manuell im Testbereich bearbeiten.
- **Kein X-Zugriff.** Lokale Adapter ersetzen Einlesen, Veröffentlichung und Nachprüfung. Keine X-Kontoprüfung, Token-Erneuerung, Postabfrage oder sonstige X-Anfrage aus dem Testablauf. Testläufe dauerhaft kennzeichnen und getrennt speichern. Auch nach Neustart, Wiederholung, Konto- oder Moduswechsel darf kein Test in die echte Versandqueue gelangen. Das unabhängige Live-Polling lässt sich separat pausieren.
- **Kosten und Diagnose.** Hinweis im Chat auf echte LLM- und Wiki-Aufrufe. Tatsächliche Kosten als Testkosten kennzeichnen und auf das globale Budget anrechnen. Keine X-Kosten. Im Testchat gilt nur das gemeinsame Tagesbudget für Modelle, keine Autoren- oder Entwurfslimits. Pro Nachricht Verarbeitungsschritte, Wiki-Abfragen, Quellen, Modell, Laufzeit und Kosten aufklappbar anzeigen. Testdaten aus Live-Statistiken heraushalten.
- **REST und Abnahme.** Unterhaltungen, Nachrichten, Status, Verlauf und Freigabe auch per geschützter REST-API anbieten. Tests mit deaktiviertem Live-Polling und überwachtem HTTP-Verkehr müssen für beide Modi, Rückfragen, Grenzfälle, Fehler und Wiederholungen null X-Anfragen nachweisen. Mit identischen Eingaben und simulierten Dienstantworten die Modell- und Wiki-Aufrufe mit dem produktiven Ablauf vergleichen.

## 1. Betriebsübersicht für den Admin

**Erste UI-Priorität.** Auf der Startseite stehen der letzte Poll, alle Queues inklusive leerer Queues und die laufenden Verarbeitungsschritte. Ein Klick auf eine Mention öffnet ihre Zeitleiste auf derselben Seite.

Beispielansicht mit fiktiven Daten

~~~text
@bot   ● Polling aktiv   Letzter Abruf 14:02:01   Nächster Abruf 14:03:01
Poll #42   2 Seiten   108 gelesen   105 neu   3 bereits bekannt   [Anzeigen]

Eingang 12 | In Arbeit 1 | Wiedervorlage 2 | Grenzfälle 3 | Review 5 | Versand 0 | Ungeklärt 1

In Arbeit
Mention   Autor   Aktueller Schritt   Seit   Versuch   Herkunft
#841      @lea    Wiki-Suche          4 s    1 von 3   Poll #42

Verlauf #841
14:02:01  ✓ Eingelesen          Seite 2
14:02:02  ✓ Vorprüfung          Direkt angesprochen
14:02:02  ✓ Limits              Freigegeben
14:02:02  – Klassifikation      Nach Vorprüfung übersprungen
14:02:03  ✓ Suchbegriffe        2 Begriffe
14:02:04  ● Wiki-Suche          Läuft
          ○ Antwort erzeugen → Validieren → Review → Versand
~~~

Jeden Schritt beim Start und beim Abschluss speichern. Die UI zeigt pro Schritt Dauer, Ergebnis, Kosten soweit bekannt und bei Fehlern den Grund sowie den nächsten Versuch. Frühere Versuche bleiben sichtbar. Mit künstlich verzögerter Wiki-Antwort testen, dass der laufende Schritt vor Abschluss sichtbar ist.

Die Startseite zeigt den aktiven X-Account, den Zeitpunkt der letzten Aktualisierung und den laufenden oder letzten Abruf. Bei einer Pause zeigt sie den Grund und den nächsten geplanten Versuch.

| Ansicht | Inhalt |
|---|---|
| Polling | Start, Ende, Dauer, Seiten, gelesene und neue Mentions, Duplikate, Kosten, Fehler und verbleibende Seiten, soweit bekannt |
| Eingang | Neu eingelesene und wartende Mentions in Verarbeitungsreihenfolge |
| In Arbeit | Aktuelle Mention und Schritt wie Vorprüfung, Klassifikation, Wiki-Suche oder Antwortentwurf |
| Wiederholungen | Fehlgeschlagener Schritt, Versuche, letzter Fehler und nächster Versuch |
| Grenzfälle | Prüfgrund, fragliche Aussagen und Quellen, Zuständigkeit (Mensch oder Prüfmodell), Wartezeit und Ergebnis |
| Review | Offene Entwürfe mit Alter und Ablaufzeit |
| Veröffentlichung | Freigegebene, gerade gesendete, fehlgeschlagene und ungeklärte Antworten sowie Fortschritt der Nachprüfung |
| Verlauf | Veröffentlicht, abgelehnt, abgelaufen oder ignoriert, jeweils mit Grund oder Link zum Post |

- Jede Queue zeigt Anzahl und Alter des ältesten Eintrags. Ein Klick öffnet die paginierte Liste mit Filtern nach Zeitraum, Status und Autor.
- Ein Klick auf einen Poll zeigt alle dabei gelesenen Mentions samt aktuellem Status. Die Detailansicht zeigt den Weg einer Mention vom Abruf bis zur Entscheidung mit Zeitstempeln, Fehlern und Entwurf.
- Die UI aktualisiert sich automatisch und auf Knopfdruck aus SQLite. Das Öffnen der Übersicht löst keine kostenpflichtigen X-Aufrufe aus.
- Queue-Zugehörigkeit aus dem gespeicherten Zustand ableiten. Für Polls, zugehörige Mentions und Verarbeitungsschritte fehlende Verlaufsdaten ergänzen. Unterbrochene Arbeit nach Neustart kenntlich machen und wieder aufnehmen.

### Anomalien und Benachrichtigungen

Direkt unter dem Live-Status zeigt die Übersicht offene Meldungen nach Dringlichkeit. Jede Meldung nennt das betroffene Konto oder den globalen Geltungsbereich, den Zeitpunkt, die Auswirkung und einen Link zur Bearbeitung.

| Meldung | Anzeige und Ziel |
|---|---|
| Ausfall | Betroffener Dienst (X, Wiki DE/EN, Modell oder Polling), letzte erfolgreiche Anfrage, nächster Versuch und Link zum Fehlerprotokoll |
| Budget | Konfigurierbare Vorwarnung und separate Meldung bei erreichtem Limit, Verbrauch, Limit, betroffene Funktionen, Rücksetzzeit und Link zur Kostenübersicht |
| Grenzfälle | Anzahl neuer und offener Fälle, davon mit menschlichem Handlungsbedarf, Alter des ältesten Falls und Link zur gefilterten Prüfqueue |

Wiederholte Fehler derselben Ursache aktualisieren eine Meldung. Gelesene, weiterhin aktive Probleme bleiben sichtbar. Nach Behebung, Budgetfreigabe oder Abschluss der Prüfung wandert die Meldung in den Verlauf. Bei vollständigem Ausfall der Anwendung bleibt ein externer Monitor nötig.

### Statistik auf der Übersichtsseite

Unter dem Live-Status stehen kompakte Diagramme mit Titel, aktuellem Wert, Einheit und Zeitverlauf. Ein gemeinsamer Zeitraumfilter bietet 24 Stunden, 7 Tage, 30 Tage oder einen eigenen Zeitraum. Standardmäßig sind die letzten 24 Stunden ausgewählt.

| Diagramm | Darstellung |
|---|---|
| Mentions | Neue und ignorierte Mentions je Zeitintervall |
| Queues | Anzahl wartender Einträge je Queue im Zeitverlauf, aus Statuswechseln rekonstruiert |
| Antworten | Erstellt, veröffentlicht, abgelehnt und abgelaufen je Zeitintervall |
| Bearbeitungszeit | Median und 95. Perzentil vom Eingang bis zum Entwurf, Wartezeit auf Freigabe separat |
| BM25-Wikis | Suchvolumen, Suchen ohne Treffer und Fehler getrennt nach Deutsch und Englisch |
| Kosten | X und Inferenz in USD je Zeitintervall, Tagesverbrauch im Verhältnis zum globalen Budget |

Klick oder Enter öffnet das Diagramm groß in einem Dialog mit exakten Werten, Legende und zugänglicher Datentabelle. Klick auf einen Datenpunkt öffnet die passenden gefilterten Vorgänge. Escape schließt den Dialog und stellt Fokus und Scrollposition wieder her.

Statistiken lokal aus SQLite für das aktive Konto berechnen. Globale Budgetwerte ausdrücklich kennzeichnen. Fehlende Historie von echten Nullwerten unterscheiden. Bei automatischer Aktualisierung Zeitraum und geöffnete Detailansicht beibehalten. Auf Desktop und Mobilgeräten mit leeren und befüllten Zeiträumen testen.

### REST, MCP und BM25-Abfragen

Unter **KI & Wissen → Wikis · REST & MCP** sind pro Sprache zwei Verbindungen unabhängig konfigurierbar. Bestehende Einstellungen und Abfragen bleiben MCP zugeordnet. REST wird je Sprache ausdrücklich aktiviert und erhält dann Vorrang. Ziele und Schlüssel bleiben getrennt.

| BM25-Wiki | REST | MCP |
|---|---|---|
| Deutsch | https://liberty-wiki-de.moltrepublic.ai/api/v1/ | https://liberty-wiki-de.moltrepublic.ai/mcp |
| Englisch | https://liberty-wiki-en.moltrepublic.ai/api/v1/ | https://liberty-wiki-en.moltrepublic.ai/mcp |

- **Priorität.** Bei Verbindungsfehlern, Indexaufbau, HTTP 408, 429 oder 5xx die gesamte Abfrage höchstens einmal über aktives MCP derselben Sprache wiederholen. Keine Ersatzsuche bei null Treffern, ungültigen Zugangsdaten oder Eingabefehlern. Manuelle Tests prüfen ausschließlich das gewählte Ziel.
- **Anbindung.** REST nutzt `GET health`, `POST search` und `GET page` gemäß [MoltRepublic](https://wikis.moltrepublic.ai/rest.html). Maximal 50 Treffer pro Seite, bis zu 100 pro Suche. MCP verwendet Streamable HTTP. Beide authentifizieren per Bearer und protokollieren das tatsächlich verwendete Protokoll.
- **Zur Laufzeit konfigurieren.** Je Wiki Aktivierung, HTTPS-Endpunkt, Schlüssel, Timeout, Trefferlimit, maximale Passagen und ignorierte Überschriften bearbeiten. Den bisherigen gemeinsamen Schlüssel als Startwert unterstützen. Neue Schlüssel verschlüsselt speichern, nur den Konfigurationsstatus anzeigen. Bei Zielwechsel keinen bisherigen Schlüssel automatisch mitsenden.
- **Testen.** Verbindung prüfen, Tools erkennen, eigene Testsuche ausführen und einen Treffer öffnen. Testaufrufe kennzeichnen. Ergebnisse vor dem Speichern prüfen können. Laufende Suchen behalten ihre Konfiguration.
- **Abfrageprotokoll.** Alle Aufrufe ab Beginn der Protokollierung live anzeigen. Nach Zeitraum, Server, Tool, Status und Mention filtern. Pings separat einblendbar. Pro Aufruf Startzeit, tatsächlichen Endpunkt, Dauer, Versuch, Status und bereinigten Fehler speichern. Keine Zugangsdaten protokollieren.
- **Suchweg nachvollziehen.** Bei `wiki_search` den tatsächlich gesendeten Suchtext und `limit`, die Treffer in Rangfolge, BM25-Scores sofern geliefert und den gemeldeten Indexzustand anzeigen. Bei `wiki_get` den angeforderten Pfad und die daraus ausgewählten Passagen zeigen. Von der Mention zur Abfrage und zurück verlinken. Leere Trefferlisten, Indexaufbau und Verbindungsfehler unterscheiden.
- **Teilbetrieb.** Bisher blockiert ein fehlgeschlagener Wiki-Ping die gesamte Polling-Runde. Bei Ausfall eines Wikis die betroffene Sprache mit sichtbarem Grund zurückstellen und die andere weiterverarbeiten. Sind beide nicht verfügbar, kostenpflichtiges Lesen pausieren.
- **Abnahme.** Beide Sprachwege mit simulierten REST- und MCP-Servern prüfen. Angezeigte Parameter mit den tatsächlich empfangenen Anfragen vergleichen. Konfigurationswechsel ohne Neustart, Teilausfall und Geheimhaltung der Schlüssel testen.

## 2. Ein aktiver X-Account

- Flyway-Migration für kontoabhängige Mentions, Entwürfe, ignorierte Mentions, Kosten, Polls und Fortschritte. Eindeutigkeit pro X-Account-ID und Mention-ID. Quellen bleiben über den Entwurf verknüpft.
- Alle Listen, Einzelzugriffe, Jobs und Veröffentlichungen auf das aktive Konto begrenzen. Token-Erneuerung und laufende Anfragen an die ursprüngliche Verbindung binden. Bei Wechsel keine weiteren Aufrufe für das alte Konto starten.
- Beim Wiederverbinden den gespeicherten Stand laden. Historie erhalten. Altdaten nur bei eindeutiger Zuordnung übernehmen, sonst separat erhalten und Veröffentlichung bis zur manuellen Zuordnung sperren.
- Vorgabe für den ersten Entwurf: finanzielle Budgets und Persona global, Verarbeitungslimits je Konto.

## 3. Mentions innerhalb des Antwortfensters vollständig abrufen

- **Frist von 24 Stunden ab Veröffentlichung auf X.** Originalzeitpunkt speichern. Nach Ausfällen nur noch relevante Zeiträume nachholen. Bereits bekannte Mentions ab einem Alter von genau 24 Stunden als abgelaufen aus allen offenen Queues nehmen und den Grund im Verlauf zeigen.
- Alter vor kostenpflichtiger Verarbeitung und direkt vor jedem Versand prüfen, auch bei manueller Freigabe und Wiederholungen. Die frühere Frist aus Review und Mention-Alter gilt. Bereits gestartete Sendungen weiter abgleichen, aber nach Ablauf nie erneut senden. Grenztests unmittelbar vor und genau bei 24 Stunden sowie nach Neustart.

- Pro Konto den letzten abgeschlossenen Cursor, das feste Abruffenster, den neuesten gefundenen Post und das nächste Seitentoken speichern.
- Vor jeder Seite Budget und Seitenlimit prüfen. Mentions, Poll-Zuordnung und Seitenfortschritt gemeinsam speichern. Kosten je API-Aufruf erfassen.
- Erst nach der letzten Seite den abgeschlossenen Cursor vorziehen. Bei Pause oder Ausfall fortsetzen. Bei ungültigem Token dasselbe Fenster erneut lesen und Duplikate überspringen.
- Vollständig eingelesene Fenster chronologisch verarbeiten. Neue Mentions während des Abrufs im nächsten Fenster berücksichtigen.

## 4. Vollautomatik, Halbautomatik und Versand

Ziel ist der vollautomatische Betrieb. Der Admin kann pro X-Konto jederzeit in der Übersicht umschalten. Aktiven Modus und Anzahl der wartenden Antworten dauerhaft anzeigen. Wechsel protokollieren und über Neustarts speichern. Für neue Konten zunächst Halbautomatik als Standard vorsehen.

- **Halbautomatik.** Der Bot erstellt Entwürfe. Der Admin kann Text bearbeiten, die Endfassung prüfen, freigeben oder ablehnen. Nach jeder Änderung erneut validieren und nur die explizit freigegebene Version senden.
- **Vollautomatik.** Neue Antworten nach erfolgreicher Prüfung ohne manuelle Freigabe veröffentlichen. Grenzfälle separat prüfen. Abmeldung, Kostenlimits, Notstopp und Schutz vor Doppelversand gelten weiterhin.
- **Wechsel zur Halbautomatik.** Vor jedem Versand den aktuellen Modus verbindlich prüfen. Noch nicht gestartete automatische Sendungen einschließlich laufender Generierungen in die Review-Queue leiten. Bereits an X übermittelte Anfragen sichtbar weiterverfolgen.
- **Wechsel zur Vollautomatik.** Bestehende Review-Entwürfe bleiben zur manuellen Freigabe liegen. Keine rückwirkende automatische Veröffentlichung. Ungeklärte Sendungen in beiden Modi separat behandeln.
- **Abnahme.** Wechsel während Generierung und unmittelbar vor Versand, Neustart, Kontowechsel sowie gleichzeitiges Bearbeiten und Freigeben prüfen.

### Eigene Queue „Grenzfälle“

- In beiden Betriebsarten unsichere, fehlende oder widersprüchliche Belege, mehrdeutige Fragen und sonstige fachliche Grenzfälle vor dem Versand ausleiten. Auch ohne fertigen Entwurf einen Prüffall anlegen. Technische Ausfälle und unklarer Versand bleiben getrennt.
- In der UI je Prüfgrund Mensch oder stärkeres Prüfmodell wählen. Modell, Prüfprompt und Kostenlimit zur Laufzeit ändern. Manuelle Übernahme jederzeit erlauben. Bei Übernahme darf ein verspätetes Modellergebnis keine Bearbeitung überschreiben.
- Originalfrage, Entwurf, markierte Aussagen, konkrete Prüfgründe, Suchabfragen und Fundstellen gemeinsam anzeigen. Der Mensch kann korrigieren, freigeben, ablehnen oder das Prüfmodell beauftragen.
- Das Prüfmodell kann den Entwurf bestätigen, mit Belegen überarbeiten oder an einen Menschen abgeben. Bei verbleibenden Zweifeln, Ausfall oder ausgeschöpftem Budget bleibt der Fall für einen Menschen offen. Keine automatische Prüfschleife.
- Halbautomatik erfordert auch nach Modellprüfung eine menschliche Freigabe. In Vollautomatik darf das Prüfmodell vollständig geklärte Fälle aller Kategorien freigeben, sofern die automatische Freigabe für den Prüfgrund per UI oder REST aktiviert ist. Sonst entscheidet ein Mensch.
- Prüfverlauf, Modellversion, Begründung, Kosten und Entscheidung in der Zeitleiste dokumentieren. Im Dashboard Anzahl, Alter und Anteil der an Menschen übergebenen Fälle anzeigen.

### Unklare Veröffentlichungen

- Vor dem Senden Konto, Freigabe und Versuch speichern. Bestätigte Antworten mit Post-ID abschließen. Eindeutige Ablehnung und unbekanntes Ergebnis getrennt anzeigen.
- Nach Timeout oder unterbrochenem Sendeversuch eigene Posts seitenweise nach Konto, Ziel-Mention, Text und Zeitraum prüfen. Fortschritt speichern und bei Budget- oder Seitenlimit später fortsetzen.
- Eindeutigen Treffer übernehmen. Bei unvollständiger Suche oder widersprüchlichen Treffern bleibt der Fall offen. Automatisch nur prüfen. Erneutes Senden erfordert eine bewusste Bestätigung mit Hinweis auf mögliche Duplikate.

## 5. Einstellungen zur Laufzeit

Alle fachlichen Einstellungen über die deutsch- und englischsprachige Admin-UI ändern, validieren, in SQLite speichern, mit Operator und Zeitpunkt protokollieren und auf Standardwerte zurücksetzen. YAML liefert Startwerte. Infrastruktur und Zugangsschlüssel bleiben in der Umgebung.

| Bereich | Konfigurierbare Werte und vorgeschlagene Defaults |
|---|---|
| Telegram | Zielchat, geschützter Bot-Token, Meldungstypen, Schwellenwerte und Testnachricht. Externe Ausfallmeldung muss auch ohne Zugriff auf den Bot-Server funktionieren. |
| Übersicht | Aktualisierungsintervall, Listengröße und Aufbewahrungsdauer der Betriebsprotokolle |
| Polling | Aktiv, 60 s Intervall, 1 h maximale Fehlerpause, 100 Mentions pro Seite, 5 Seiten pro Runde, 3 Verarbeitungsversuche |
| Nachprüfung | Automatisch aktiv, 60 s Wartezeit, alle 5 min, 5 Prüfversuche, 100 Posts pro Seite, 5 Seiten pro Runde |
| Antworten | Automatische Freigabe je Prüfgrund, maximales Mention-Alter (24 h), Vorprüfung, Textlängen, Review-Frist, Entwurfs- und Autorenlimits, Budgets und API-Preise |
| KI und Wiki | Modelle und Prompts je Aufgabe, Persona, Antwortregeln, blockierte Anbieter und Anzahl der Quellen |

Scheduler dynamisch steuern. Änderungen ohne Neustart übernehmen. Abrufparameter innerhalb eines begonnenen Fensters stabil halten. Polling-Pause, Ablauf von Entwürfen und Nachprüfung unabhängig steuern.

### LLM-Modelle je Aufgabe auswählen

- Beim Öffnen der Modellkonfiguration und über „Modelle aktualisieren“ ruft der Server die verfügbaren Modell-IDs live über die API des konfigurierten Anbieters ab. Zeitpunkt und Status des Abrufs anzeigen. Der API-Schlüssel bleibt auf dem Server.
- Je eine Auswahlliste für Klassifikation, Suchbegriffe, Antwortentwurf und Grenzfallprüfung. Dasselbe Modell darf mehrere Aufgaben übernehmen. Die bisherigen Werte als Erstauswahl übernehmen. Änderungen gelten ab dem nächsten Auftrag ohne Neustart, auch im Testchat.
- Bei API-Ausfall die letzte erfolgreiche Liste als veraltet kennzeichnen. Bestehende Zuordnungen erhalten, verschwundene Modelle markieren und niemals stillschweigend ersetzen. Pro Ausführung Aufgabe und tatsächlich verwendete Modell-ID in der Zeitleiste anzeigen.
- Modellliste abrufen, aktualisieren und Zuordnungen lesen oder ändern auch per geschützter REST-API und ohne JavaScript ermöglichen.

## 6. Reihenfolge und Abnahme

Vorab den gemeldeten Status 999 nach dem Login untersuchen. Prüfen, ob ein gespeichertes Fehlerziel die Weiterleitung auslöst. Für diesen Fall auf die Übersicht zurückfallen und gültige Zielseiten beibehalten.

1. Kontozuordnung und Migration mit eindeutigen und unklaren Altdaten testen. Konto A → B → A einschließlich laufender Anfragen und fremder Draft-IDs prüfen.
2. Poll-Verlauf und Pagination umsetzen. 250 Mentions, Abbruch auf Seite 3, Neustart, abgelaufenes Token und Budgetpause ohne Lücken oder doppelte Verarbeitung testen.
3. Veröffentlichungsstatus und Nachprüfung umsetzen. Treffer auf Seite 4, Timeout nach erfolgreichem Senden und Absturz ohne automatischen Zweitversand testen.
4. Queue-Ansichten und Einstellungen je Schritt mitliefern. Zähler, Detailverlauf, Kontowechsel, Pausieren und Änderungen im laufenden Betrieb prüfen.
5. Dokumentation aktualisieren, Maven-Verifikation und Container-Build ausführen.

## 7. Produktionsreife

Empfehlungen zusätzlich zu den Abschnitten 1 bis 6. Die X-Freigabe wurde vom Betreiber bestätigt.

### Vor dem öffentlichen Start

- **X-Freigabe dokumentieren.** Die [X-Automatisierungsregeln, Abschnitt III.A.3](https://help.x.com/en/rules-and-policies/x-automation) verlangen für KI-Antwortbots vorab eine ausdrückliche schriftliche Genehmigung. Laut Betreiber liegt die schriftliche Freigabe für den vollautomatischen Betrieb vor.
- **Abmeldung und Sendekontrolle.** Einfache Abmeldung anbieten, pro Nutzer speichern und auch auf offene Entwürfe anwenden. Vor dem Senden prüfen, ob der Ausgangspost noch existiert, die Ansprache eindeutig war und noch keine Antwort vorliegt.
- **Notstopp.** Alle neuen kostenpflichtigen Aufrufe und Veröffentlichungen sofort sperren. Zustand über Neustarts erhalten und bereits laufende Anfragen anzeigen. Vorschau ohne Versand ermöglichen.
- **Kostenkontrolle.** Kosten für Abruf, Modellaufrufe und Versand vorab reservieren, danach abrechnen. Bei unbekannten Kosten warnen. Wo verfügbar zusätzliche Anbieterlimits setzen.
- **Telegram-Alarmierung.** Ein vom Bot-Server unabhängiger Monitor meldet Totalausfälle und Wiederherstellung per Telegram. Ausfall des gesamten Servers im Abnahmetest simulieren. Bei ausbleibenden Polls, abgelaufener X-Verbindung, wachsendem Rückstau, ungeklärtem Versand oder Budgetgrenzen per Telegram benachrichtigen. Geplante Pausen berücksichtigen.
- **Wiederherstellung.** Regelmäßige verschlüsselte SQLite-Sicherungen außerhalb des Servers und getrennte Schlüsselsicherung vorsehen. Wiederherstellung testen. Nach Restore oder Deployment-Rollback Versand erst nach Abgleich der zwischenzeitlichen Antworten freigeben.
- **Adminzugang und Datenhaltung.** Zweiten Faktor oder vorgeschaltete Anmeldung mit MFA einrichten. Adminaktionen nachvollziehbar protokollieren. Löschfristen für Inhalte und Logs festlegen. Testzugänge und Testdatenbanken vom Produktivbetrieb trennen.

### Für den laufenden Betrieb

- Optional Entwürfe neu generieren und Versionen vergleichen.
- Dauerhaft fehlgeschlagene Mentions separat anzeigen und gezielt erneut verarbeiten. Temporäre Limits mit Wiedervorlage behandeln.
- Deutsche und englische Testfragen mit erwarteten Quellen vor Modell- oder Promptwechseln prüfen. Unbelegte Aussagen, erfundene Zitate und Anweisungen in Fremdtexten gezielt testen.
- Abnahmetest mit simuliertem X-Dienst für Ausfall, Rate-Limit, Kontowechsel, Abmeldung, Notstopp und Wiederherstellung. Kein unbeabsichtigter Versand in diesen Szenarien.
