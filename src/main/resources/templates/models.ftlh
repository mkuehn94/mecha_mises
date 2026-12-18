<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de = .lang == "de">
<#macro field name label current>
    <label for="${name}">${label}</label>
    <select name="${name}" id="${name}" required>
        <#if !options.ids()?seq_contains(current)>
            <option value="${current}" selected>${current} · ${de?then("Nicht gelistet", "Not listed")}</option>
        </#if>
        <#list options.ids() as id>
            <option value="${id}"<#if id == current> selected</#if>>${id}</option>
        </#list>
    </select>
</#macro>

<@layout.page titleKey="models.title">
    <p><a href="<@spring.url "/models/provider"/>"><@spring.message "provider.title"/> · ${de?then("API-Adresse und Schlüssel","API URL and key")}</a></p>
    <#if RequestParameters.saved??><p role="status"><@spring.message "settings.saved"/></p></#if>
    <#if RequestParameters.invalid??>
        <p role="alert">${de?then("Eingaben ungültig oder veraltet. Bitte prüfen.", "Invalid or outdated settings. Please check your entries.")}</p>
    </#if>
    <#if options.stale()>
        <p role="alert">${de?then("Modellliste nicht erreichbar. Letzter bekannter Stand.", "Unavailable model catalog. Showing last known values.")}</p>
    </#if>
    <p class="note">
        <#if options.fetchedAt()??>${de?then("Letzter Abruf", "Last updated")} ${options.fetchedAt()?string} · </#if>
        <a href="<@spring.url "/models"/>">${de?then("Modelle aktualisieren", "Refresh models")}</a>
    </p>
    <form method="post" action="<@spring.url "/models"/>">
        <@layout.csrf/>
        <#assign current = options.current().models()>
        <input type="hidden" name="version" value="${options.current().version()?c}">
        <@field "classification" de?then("Klassifikation","Classification") current.classification()/>
        <@field "searchTerms" de?then("Suchbegriffe","Search terms") current.searchTerms()/>
        <@field "reply" de?then("Antwortentwurf","Reply") current.reply()/>
        <@field "review" de?then("Grenzfallprüfung","Review") current.review()/>
        <button type="submit" class="primary"><@spring.message "settings.save"/></button>
    </form>
    <form method="post" action="<@spring.url "/models/instructions"/>">
        <@layout.csrf/>
        <h2>${de?then("Anweisungen und Anbieter","Instructions and providers")}</h2>
        <input type="hidden" name="version" value="${instructions.version()?c}">
        <label>${de?then("Klassifikation","Classification")}
            <textarea name="classification" rows="9" maxlength="32000" required>${instructions.classification()}</textarea>
        </label>
        <p class="note">${de?then("Die Antwort IGNORE verwirft die Mention.", "An IGNORE response discards the mention.")}</p>
        <label>${de?then("Suchbegriffe","Search terms")}
            <textarea name="searchTerms" rows="7" maxlength="32000" required>${instructions.searchTerms()}</textarea>
        </label>
        <label>${de?then("Blockierte Anbieter bei Surplus Intelligence (kommagetrennt)","Blocked providers at Surplus Intelligence (comma-separated)")}
            <input name="blockedProviders" value="${instructions.blockedProviders()?join(", ")}">
        </label>
        <button type="submit" class="primary"><@spring.message "settings.save"/></button>
    </form>
</@layout.page>
