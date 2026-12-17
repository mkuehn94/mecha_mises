<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang=="de">
<#if RequestParameters.configured??><p role="status"><@spring.message "settings.saved"/></p></#if>
<#if RequestParameters.checked??>
    <#assign messages={
        "STALE":de?then("Stand veraltet.","Settings changed."),
        "FOUND":de?then("Antwort gefunden.","Reply found."),
        "NOT_FOUND":de?then("Keine Antwort gefunden. Kein erneuter Versand.","No matching reply found. Nothing was sent."),
        "PAUSED":de?then("Prüfung pausiert.","Check paused."),
        "INCOMPLETE":de?then("Prüfung unvollständig.","Check incomplete.")
    }>
    <p role="status">${messages[RequestParameters.checked]!}</p>
</#if>
<details>
    <summary>${de?then("Automatische Nachprüfung","Automatic reply checks")}</summary>
    <p>${de?then("Die Prüfung sucht auf X nach Antworten. Sie löst keinen Versand aus.","Checks look up replies on X. They never send a post.")}</p>
    <form method="post" action="<@spring.url "/drafts/checks"/>">
        <@layout.csrf/>
        <input type="hidden" name="account" value="${checkPolicy.account()}">
        <input type="hidden" name="version" value="${checkPolicy.version()?c}">
        <label>${de?then("Automatisch prüfen","Check automatically")}
            <select name="enabled">
                <option value="true"<#if checkPolicy.enabled()> selected</#if>>${de?then("Ja","Yes")}</option>
                <option value="false"<#if !checkPolicy.enabled()> selected</#if>>${de?then("Nein","No")}</option>
            </select>
        </label>
        <label>${de?then("Erste Prüfung nach (s)","Delay before first check (s)")}
           <input name="initialDelaySeconds" type="number" min="0" max="86400" value="${checkPolicy.initialDelaySeconds()?c}" required></label>
        <label>${de?then("Intervall (s)","Interval (s)")}
           <input name="intervalSeconds" type="number" min="10" max="86400" value="${checkPolicy.intervalSeconds()?c}" required></label>
        <label>${de?then("Maximale Prüfungen","Maximum checks")}
           <input name="maxAttempts" type="number" min="1" max="100" value="${checkPolicy.maxAttempts()?c}" required></label>
        <label>${de?then("Posts pro Seite","Posts per page")}
           <input name="pageSize" type="number" min="5" max="100" value="${checkPolicy.pageSize()?c}" required></label>
        <button type="submit"><@spring.message "settings.save"/></button>
    </form>
</details>
