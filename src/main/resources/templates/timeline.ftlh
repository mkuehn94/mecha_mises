<#import "labels.ftlh" as labels>
<#import "/spring.ftl" as spring>
<#import "layout.ftlh" as layout>
<#import "activity.ftlh" as a>
<@layout.page titleKey="queues.title">
<a href="<@spring.url "/queues"/>"><@spring.message "queue.all"/></a>
<div data-live data-refresh="${overviewPolicy.refreshSeconds()?c}">
<@a.refresh/>
<section>
    <#assign row=timeline.mention()>
    <h2><@spring.message "queue.${row.queue()}"/> · #${row.id()}</h2>
    <p>${row.text()}</p>
    <p><a href="<@spring.url "/wikis"/>?mention=${row.id()?url("UTF-8")}"><@spring.message "wikis.title"/></a></p>
    <small><@a.time row.received()/> · ${(row.language()=="GERMAN")?then("DE","EN")} · <@spring.message "queue.author"/> ${row.author()}
    <#if row.poll()??> · <a href="<@spring.url "/queues"/>?poll=${row.poll()?c}">Poll #${row.poll()?c}</a></#if>
    · <@spring.message "queue.failures"/> ${row.failures()}</small>
    <#if row.reason()??><p><@labels.label "ignored" row.reason()/></p></#if>
</section>
<section>
    <h2><@spring.message "queue.steps"/></h2>
    <#list timeline.steps() as step>
    <div class="entry">
        <small><@a.time step.started()/> · ${((step.finished()!now)-step.started())?c} ms · <@spring.message "queue.attempt"/> ${step.attempt()}</small>
        <strong><@labels.label "step" step.name()/> · <@spring.message "queue.${step.status()}"/></strong>
        <#if step.models()??><code>${step.models()}</code></#if>
        <#if step.usd()??><small>${step.usd()?c} USD</small></#if>
        <#if step.detail()??>${step.detail()}</#if>
    </div>
    <#else><@spring.message "queue.empty"/></#list>
</section>
</div>
</@layout.page>
