<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang=="de">
<@layout.page titleKey="failed.title">
    <p>${de?then("Ein neuer Versuch kann Modellkosten verursachen. Die Antwort bleibt zur Prüfung in den Entwürfen.", "Retrying can incur model costs. The reply stays in drafts for review.")}</p>
    <#if blocked??><p role="alert" class="notice error">${de?then("Erneute Verarbeitung nicht möglich", "Cannot reprocess")} · ${blocked}</p></#if>
    <#list failures as item>
        <article>
            <strong>#${item.id()} · ${item.attempts()} ${de?then("Versuche","attempts")}</strong>
            <blockquote>${item.text()}</blockquote>
            <p>${item.detail()}</p>
            <form method="post" action="<@spring.url '/mentions/'+item.id()+'/reprocess'/>">
                <@layout.csrf/>
                <input type="hidden" name="account" value="${item.account()}">
                <input type="hidden" name="attempts" value="${item.attempts()?c}">
                <button type="submit">${de?then("Erneut verarbeiten","Reprocess")}</button>
            </form>
        </article>
    <#else>
        <p>${de?then("Keine fehlgeschlagenen Mentions auf dieser Seite.", "No failed mentions on this page.")}</p>
    </#list>
    <#if page gt 1><a href="?page=${(page-1)?c}">${de?then("Zurück","Previous")}</a></#if>
    <#if failures?size==50><a href="?page=${(page+1)?c}">${de?then("Weiter","Next")}</a></#if>
</@layout.page>
