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
    <#if RequestParameters.saved??><p role="status"><@spring.message "settings.saved"/></p></#if>
    <#if RequestParameters.invalid??>
        <p role="alert">${de?then("Zuordnung nicht mehr gültig. Bitte erneut auswählen.", "Selection out of date. Please choose again.")}</p>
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
</@layout.page>
