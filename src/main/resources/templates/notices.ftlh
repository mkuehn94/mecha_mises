<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "activity.ftlh" as a>
<#assign targets={"cases":"/cases", "backlog":"/queues","retry":"/queues?queue=retry","uncertain":"/queues?queue=uncertain","wikiDE":"/wikis","wikiEN":"/wikis","model":"/models","stale":"/operations","pollError":"/queues"}>
<#macro active incidents buttons=false>
<#list incidents as item>
<article class="incident">
    <strong><a href="<@spring.url (targets[item.code()]!"/alerts")/>"><@spring.message "alert.${item.code()}"/></a> ${item.detail()}</strong>
    <small><@a.time item.opened()/></small>
    <#if item.acknowledged()??><small><@spring.message "alert.read"/></small>
    <#elseif buttons>
        <form action="<@spring.url '/alerts/'/>${item.id()?c}/ack" method="post">
            <@layout.csrf/>
            <button type="submit"><@spring.message "alert.ack"/></button>
        </form>
    <#else><a href="<@spring.url '/alerts'/>"><@spring.message "alerts.title"/></a></#if>
    <#if item.delivered()??><small>Telegram ✓</small></#if>
</article>
</#list>
</#macro>
