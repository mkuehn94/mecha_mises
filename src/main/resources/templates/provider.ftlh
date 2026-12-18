<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang=="de">
<@layout.page titleKey="provider.title">
    <#if RequestParameters.saved??><p role="status"><@spring.message "settings.saved"/></p></#if>
    <#if RequestParameters.conflict??><p role="alert">${de?then("Die Einstellungen wurden zwischenzeitlich geändert. Bitte erneut prüfen.", "Settings changed. Review the current values.")}</p></#if>
    <#if RequestParameters.invalid??><p role="alert">${de?then("Bitte HTTPS-Adresse, Timeout und Schlüssel prüfen. Bei einem Anbieterwechsel einen neuen Schlüssel eingeben oder den alten entfernen.", "Check the HTTPS URL, timeout and key. When changing providers, enter a new key or remove the old one.")}</p></#if>
    <form method="post" action="<@spring.url '/models/provider'/>">
        <@layout.csrf/>
        <input type="hidden" name="version" value="${provider.version()?c}">
        <h2>${(provider.baseUrl()=="https://api.surplusintelligence.ai/v1")?then("Surplus Intelligence", de?then("Modellverbindung","Model connection"))}</h2>
        <p class="note">${de?then("Diese Verbindung gilt für alle Modellaufgaben und den Testchat.", "This connection applies to all model tasks and the test chat.")}</p>
        <label for="baseUrl">${de?then("API-Basisadresse (OpenAI-kompatibel)","API base URL (OpenAI compatible)")}</label>
        <input type="url" required id="baseUrl" name="baseUrl" value="${provider.baseUrl()}" list="providers">
        <datalist id="providers"><option value="https://api.surplusintelligence.ai/v1">Surplus Intelligence</option>
            <option value="https://api.venice.ai/api/v1">Venice</option>
        </datalist>
        <label for="apiKey">${de?then("API-Schlüssel des Anbieters","Provider API key")} · ${provider.configured()?then(de?then("hinterlegt","configured"),de?then("fehlt","missing"))}</label>
        <#if !provider.canStoreKey()>
            <p class="note">${de?then("Zum Speichern eines Schlüssels zuerst TOKEN_ENCRYPTION_KEY auf dem Server setzen.","Set TOKEN_ENCRYPTION_KEY on the server before storing a key.")}</p>
        </#if>
        <input id="apiKey" type="password" name="apiKey" autocomplete="new-password" maxlength="4096" <#if !provider.canStoreKey()>disabled</#if> placeholder="${de?then("Leer lassen zum Beibehalten","Leave blank to keep current key")}">
        <#if provider.configured()><label><input type="checkbox" name="clearKey" value="true"> ${de?then("Schlüssel entfernen","Remove key")}</label></#if>
        <label for="timeoutSeconds">${de?then("Zeitlimit in Sekunden","Timeout in seconds")}</label>
        <input id="timeoutSeconds" type="number" min="1" max="300" required name="timeoutSeconds" value="${provider.timeoutSeconds()?c}">
        <button class="primary"><@spring.message "settings.save"/></button>
    </form>
    <p><a href="<@spring.url '/models'/>">${de?then("Modelle live abrufen und Aufgaben zuweisen","Fetch live models and assign tasks")} →</a></p>
</@layout.page>
