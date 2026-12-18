<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de = .lang == "de">
<@layout.page titleKey="wikis.title">
    <#if RequestParameters.saved??><p role="status"><@spring.message "settings.saved"/></p></#if>
    <#if wikiStatus??>
        <p role="alert" class="error">${wikiLanguage} · REST · HTTP ${wikiStatus?c} · <@labels.wikiHint wikiStatus?c/></p>
    </#if>
    <#if failed??><p role="alert" class="error">${de?then("Vorgang fehlgeschlagen. Einstellungen, Schlüssel und Erreichbarkeit prüfen.", "Operation failed. Check settings, key and connectivity.")}</p></#if>
    <#if probe??><section><h2>${de?then("Testergebnis","Test result")}</h2><p class="passage">${probe}</p></section></#if>
    <p>${de?then("REST hat Vorrang. Bei vorübergehenden Ausfällen übernimmt MCP derselben Sprache. Tests nutzen nur die gewählte Verbindung.", "REST takes priority. During temporary outages, MCP takes over in the same language. Tests use only the selected connection.")}</p>
    <#list ["DE", "EN"] as language>
    <#assign connections=overview.servers()?filter(item -> item.server().language()?string == language)?reverse>
    <#assign restReady=connections[0].server().enabled() && connections[0].keyConfigured()>
    <div class="dashboard">
    <#list connections as summary>
        <#assign s=summary.server() rest=s.protocol()?string=="REST">
        <section>
        <h2>${language} · ${s.protocol()?string}</h2>
        <p class="note">${s.endpoint()?string}</p>
        <p><strong><#if !s.enabled()>${de?then("Deaktiviert","Disabled")}<#elseif !summary.keyConfigured()>${de?then("Schlüssel fehlt","Key missing")}<#elseif !rest && restReady>${de?then("Ersatz bei Ausfall","Fallback")}<#else>${de?then("Primär","Primary")}</#if></strong>
            · API-Key: ${summary.keyConfigured()?then("✓","–")}</p>
        <details>
        <summary>${de?then("Konfigurieren und testen","Configure and test")}</summary>
        <form method="post" action="<@spring.url "/wikis"/>">
            <@layout.csrf/>
            <input type="hidden" name="version" value="${summary.version()?c}">
            <input type="hidden" name="language" value="${s.language()?string}">
            <input type="hidden" name="protocol" value="${s.protocol()?string}">
            <label>${de?then("Aktiv","Enabled")}
              <select name="enabled">
                <option value="true"<#if s.enabled()> selected</#if>>${de?then("Ja","Yes")}</option>
                <option value="false"<#if !s.enabled()> selected</#if>>${de?then("Nein","No")}</option>
              </select>
            </label>
            <label>${rest?then(de?then("REST-Basis-URL","REST base URL"),"MCP URL")}<input type="url" required name="endpoint" value="${s.endpoint()?string}"></label>
            <label>${de?then("Neuer Schlüssel bei URL-Wechsel erforderlich","Changing the URL requires a new key")}
                <input type="password" name="apiKey" autocomplete="new-password"></label>
            <label>Timeout (s)<input type="number" name="timeoutSeconds" min="1" max="120" required value="${s.timeoutSeconds()?c}"></label>
            <label>${de?then("Max. Treffer","Max hits")}<input type="number" name="maxHits" min="1" max="100" required value="${s.maxHits()?c}"></label>
            <label>${de?then("Max. Passagen","Max passages")}<input type="number" name="maxPassages" min="1" max="100" required value="${s.maxPassages()?c}"></label>
            <label>${de?then("Ignorierte Überschriften, eine pro Zeile","Ignored headings, one per line")}
                <textarea rows="4" name="ignoredHeadings">${s.ignoredHeadings()?sort?join("\n")}</textarea></label>
            <button type="submit" class="primary" name="action" value="SAVE"><@spring.message "settings.save"/></button>
            <label>${de?then("Suchtext oder Seitenpfad","Query or page path")}<input name="argument"></label>
            <div class="actions">
                <button name="action" value="PING">${rest?then("GET health","Ping")}</button>
                <#if !rest><button name="action" value="TOOLS">Tools</button></#if>
                <button name="action" value="SEARCH">${rest?then("POST search","wiki_search")}</button>
                <button name="action" value="PAGE">${rest?then("GET page","wiki_get")}</button>
            </div>
        </form>
        </details>
        </section>
    </#list>
    </div>
    </#list>
    <section data-live data-refresh="${overviewPolicy.refreshSeconds()?c}">
        <h2>${de?then("Letzte Abfragen","Recent queries")}</h2>
        <a href="<@spring.url "/wikis"/>">${de?then("Alle aktualisieren","Refresh all")}</a>
        <small class="error" hidden data-disconnected><@spring.message "queue.disconnected"/></small>
        <script src="<@spring.url "/live.js"/>" defer></script>
        <#list overview.calls() as call>
            <details>
                <summary>${call.startedAt()?string} · ${call.language()} · ${call.protocol()} · <@labels.wikiOperation call.protocol() call.tool()/> · <@labels.label "wiki" call.status()/><#if call.test()> · Test</#if> · ${call.argument()}</summary>
                <p>${call.endpoint()} · ${call.durationMs()!"–"} ms
                <#if call.maxHits()??> · Limit ${call.maxHits()}</#if>
                <#if call.hitCount()??> · ${de?then("Treffer","Hits")} ${call.hitCount()}</#if>
                <#if call.mentionId()?? && !call.test()>
                    · <a href="<@spring.url "/queues/"/>${call.mentionId()?url("UTF-8")}">#${call.mentionId()}</a>
                </#if></p>
                <#if call.status()=="ERROR" && (call.result()!"")?matches("HTTP [0-9]{3}")>
                    <p class="error">${call.result()} · <@labels.wikiHint call.result()?keep_after("HTTP ")/></p>
                <#else><p class="passage">${call.result()!}</p></#if>
            </details>
        <#else><p>${de?then("Noch keine Abfragen","No queries yet")}</p></#list>
    </section>
</@layout.page>
