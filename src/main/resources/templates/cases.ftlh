<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#assign de=.lang=="de">
<#macro events rows>
    <#list rows as e>
    <details>
        <summary>#${e.revision()} · ${e.at()?string} · <@labels.label "owner" e.owner()/> · ${e.actor()} · ${e.model()!} · $${e.cost()?c}</summary>
        <p>${e.text()}</p><p>${e.explanation()}</p><p class="passage">${e.evidence()}</p>
    </details>
    </#list>
</#macro>

<@layout.page titleKey="cases.title">
    <#if RequestParameters.saved??><p role="status">${de?then("Gespeichert","Saved")}</p></#if>
    <#if RequestParameters.failed??><p role="alert" class="error">${de?then("Ungültige Eingabe oder veralteter Stand.","Invalid input or outdated version.")}</p></#if>
    <p>${de?then("Prüfmodell","Review model")} · <a href="<@spring.url "/models"/>">${overview.model()}</a></p>
    <@events overview.history()/>
    <#list overview.entries() as entry>
        <#assign item=entry.item()>
        <section>
        <h2>#${item.mention()} · <@spring.message "ignored.${item.reason()?string}"/></h2>
        <p class="note">${item.flaggedAt()?string} · <@labels.label "owner" item.owner()/> · ${item.detail()}</p>
        <#if item.parent()??><blockquote class="parent">${item.parent()}</blockquote></#if>
        <blockquote>${item.question()}</blockquote>
        <a href="<@spring.url "/wikis"/>?mention=${item.mention()?url("UTF-8")}">${de?then("Quellen und Suche","Sources and queries")}</a>
        <@events entry.history()/>
        <form method="post" action="<@spring.url "/cases"/>">
          <@layout.csrf/>
          <input type="hidden" name="account" value="${item.account()}">
          <input type="hidden" name="mention" value="${item.mention()}">
          <input type="hidden" name="revision" value="${item.revision()?c}">
          <label>${de?then("Antwort","Reply")}<textarea name="text" rows="4">${item.text()}</textarea></label>
          <div class="actions">
            <button name="action" value="TAKE">${de?then("Übernehmen und speichern","Take over and save")}</button>
            <button name="action" value="MODEL">${de?then("Modell prüfen lassen","Ask review model")}</button>
            <button name="action" value="DRAFT" class="primary">${de?then("Entwurf erstellen","Create draft")}</button>
            <button name="action" value="DENY">${de?then("Ablehnen","Deny")}</button>
          </div>
        </form>
        </section>
    <#else><p>${de?then("Keine offenen Grenzfälle.","No open cases.")}</p></#list>
    <section>
        <h2>${de?then("Regeln für neue Grenzfälle","Rules for new cases")}</h2>
        <#list overview.policies() as p>
        <details>
            <summary><@spring.message "ignored.${p.reason()?string}"/></summary>
            <form method="post" action="<@spring.url "/cases/policy"/>">
              <@layout.csrf/>
              <input type="hidden" name="account" value="${p.account()}">
              <input type="hidden" name="reason" value="${p.reason()?string}">
              <input type="hidden" name="version" value="${p.version()?c}">
              <label><input type="checkbox" name="useModel" value="true" <#if p.useModel()>checked</#if>>${de?then("Im Automatikmodus einmal prüfen","Review once in automatic mode")}</label>
              <label><input type="checkbox" name="allowPublish" value="true" <#if p.allowPublish()>checked</#if>>${de?then("Bei bestätigten Quellen automatisch versenden","Publish automatically with confirmed sources")}</label>
              <label>${de?then("Tageslimit in USD","Daily limit in USD")}<input type="number" step="any" min="0" name="dailyLimit" value="${p.dailyLimit()?c}" required></label>
              <label>Prompt<textarea name="prompt" required rows="4">${p.prompt()}</textarea></label>
              <button type="submit"><@spring.message "settings.save"/></button>
            </form>
        </details>
        </#list>
    </section>
</@layout.page>
