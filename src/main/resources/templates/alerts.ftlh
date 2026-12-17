<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "activity.ftlh" as a>
<#import "notices.ftlh" as notices>
<@layout.page titleKey="alerts.title">
<#assign settings=report.settings()>
<#assign rules=settings.rules()>
<#if result??><p role="status"><@spring.message "alert.${result}"/></p></#if>
<#if !report.active()?has_content><p><@spring.message "alert.none"/></p></#if>
<@notices.active report.active() true/>
<form method="post" action="<@spring.url '/alerts'/>">
    <h2>Telegram</h2>
    <@layout.csrf/>
    <input type="hidden" name="revision" value="${settings.revision()?c}">
    <label>Chat ID<input name="chat" value="${settings.chat()}" pattern="-?[0-9]{1,20}"></label>
    <label>Bot token <#if settings.configured()>✓</#if><input type="password" name="token" autocomplete="new-password"></label>
    <p class="note"><@spring.message "alert.hint"/></p>
    <label><@spring.message "alert.warning"/><input type="number" name="warning" min="1" max="100" required value="${rules.warning()?c}"></label>
    <label><@spring.message "alert.threshold"/><input type="number" name="backlog" min="1" max="100000" required value="${rules.backlog()?c}"></label>
    <label><@spring.message "alert.grace"/><input type="number" name="staleMinutes" min="1" max="10080" required value="${rules.staleMinutes()?c}"></label>
    <#list ["OUTAGE","BUDGET","QUEUE","CASES"] as route>
        <label class="route"><input type="checkbox" name="routes" value="${route}" <#if rules.routes()?map(r -> r?string)?seq_contains(route)>checked</#if>> <@spring.message "alert.${route}"/></label>
    </#list>
    <button class="primary" type="submit"><@spring.message "settings.save"/></button>
</form>
<#if settings.configured()>
<form method="post" action="<@spring.url '/alerts/test'/>"><@layout.csrf/><button type="submit"><@spring.message "alert.test"/></button></form>
</#if>
<section>
    <h2><@spring.message "alert.history"/></h2>
    <#list report.history() as incident>
        <p><@spring.message "alert.${incident.code()}"/> ${incident.detail()} · <small><@a.time incident.opened()/> – <@a.time incident.closed()/></small></p>
    <#else><p class="note"><@spring.message "queue.empty"/></p></#list>
</section>
</@layout.page>
